/*
 * Copyright (C) 2026 compose-jindong
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.github.compose.jindong.core.executor

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.TimeSource

/** Serializes native start/stop so a stale handle cannot cancel its replacement. */
internal class PlaybackSessions(private val timeSource: TimeSource = TimeSource.Monotonic) {
  private val lock = PlaybackLock()
  private var current: Session? = null
  private var released = false
  private var lockDepth = 0
  private val waiters = mutableListOf<CompletableDeferred<Unit>>()

  // A waiter can resume inline and start playback, so resume it only after the outermost lock is released.
  fun <T> withLock(action: () -> T): T {
    var toResume = emptyList<CompletableDeferred<Unit>>()
    try {
      return lock.withLock {
        lockDepth++
        try {
          action()
        } finally {
          if (--lockDepth == 0) {
            toResume = waiters.toList()
            waiters.clear()
          }
        }
      }
    } finally {
      toResume.forEach { it.complete(Unit) }
    }
  }

  fun start(playback: () -> NativePlayback?): Session = withLock {
    check(!released) { "HapticExecutor has been released" }
    current?.cancel()
    Session(playback()).also { current = it }
  }

  /**
   * Begins the current session if it is pending, or ends it with [failure]. A session that was cancelled
   * or replaced never begins.
   */
  fun beginPending(failure: Throwable? = null) = withLock { current?.begin(failure) }

  fun cancel() = withLock {
    current?.cancel()
  }

  fun cancelFromNativeCallback(dispose: () -> Unit) {
    withLock {
      val session = current
      if (session == null) runCatching(dispose) else session.cancelFromNativeCallback(dispose)
    }
  }

  val isReleased: Boolean get() = withLock { released }

  fun release(dispose: () -> Unit) = withLock {
    if (!released) {
      released = true
      try {
        current?.cancel()
      } finally {
        dispose()
      }
    }
  }

  inner class Session internal constructor(playback: NativePlayback?) : HapticHandle {
    private var durationMs: Long? = if (playback == null) 0L else playback.durationMs
    private var completion = playback?.completion
    private var stop = playback?.stop
    private var pendingBegin = playback?.begin
    private var expiry = HandleExpiry(durationMs, timeSource)
    private val begun = pendingBegin?.let { CompletableDeferred<Unit>() }
    private val finished = CompletableDeferred<Unit>()
    private var ended = false

    internal val isPending: Boolean get() = withLock { pendingBegin != null }

    override val isActive: Boolean
      get() = withLock {
        current === this && !ended &&
          completion?.finished?.isCancelled != true &&
          (pendingBegin != null || !expiry.isExpired || completion?.finished?.isCompleted == false)
      }

    override val failure: Throwable? get() = withLock { completion?.failure }

    // Playback time counts from here, not from the request, so a slow start never shortens the session.
    internal fun begin(failure: Throwable?) {
      val begin = pendingBegin ?: return
      pendingBegin = null
      try {
        val native = if (failure == null) begin() else failedPlayback(failure)
        durationMs = if (native == null) 0L else native.durationMs
        completion = native?.completion
        stop = native?.stop
      } finally {
        expiry = HandleExpiry(durationMs, timeSource)
        begun?.let { waiters += it }
      }
    }

    override fun cancel() = finish { stopNative -> stopNative?.invoke() }

    // Record every cleanup failure before finish can resume an unconfined waiter.
    fun cancelFromNativeCallback(dispose: () -> Unit) = finish { stopNative ->
      try {
        stopNative?.invoke()
      } catch (error: Throwable) {
        completion?.recordCleanupFailure(error)
      }
      try {
        dispose()
      } catch (error: Throwable) {
        completion?.recordCleanupFailure(error)
      }
    }

    private fun finish(cleanup: ((() -> Unit)?) -> Unit) = withLock {
      if (!ended) {
        ended = true
        pendingBegin = null
        val stopNative = stop
        stop = null
        val ownsPlayback = current === this
        if (ownsPlayback) current = null
        try {
          cleanup(if (ownsPlayback) stopNative else null)
        } finally {
          waiters += finished
          begun?.let { waiters += it }
        }
      }
    }

    suspend fun awaitCompletion() {
      var failure: Throwable? = null
      try {
        begun?.await()
        val completion = completion
        val durationMs = durationMs
        if (completion == null) {
          if (isActive) {
            if (durationMs == null) finished.await() else withTimeoutOrNull(durationMs) { finished.await() }
          }
        } else {
          coroutineScope {
            val logicalEnd = async { if (durationMs == null) awaitCancellation() else delay(durationMs) }
            try {
              select<Unit> {
                finished.onAwait { }
                completion.finished.onAwait {
                  select<Unit> {
                    finished.onAwait { }
                    logicalEnd.onAwait { }
                  }
                }
              }
            } finally {
              logicalEnd.cancel()
            }
          }
        }
        completion?.failure?.let { throw it }
      } catch (error: Throwable) {
        failure = error
        throw error
      } finally {
        try {
          cancel()
        } catch (stopError: Throwable) {
          if (failure == null) throw stopError
          failure.addSuppressed(stopError)
        }
      }
    }
  }
}

/** A started playback. A null [durationMs] stays active until it is stopped or fails. */
internal class NativePlayback(
  val durationMs: Long?,
  val completion: NativePlaybackCompletion? = null,
  val begin: (() -> NativePlayback?)? = null,
  val stop: (() -> Unit)? = null,
)

/** A session that stays active without native output until [PlaybackSessions.beginPending] runs [begin]. */
internal fun pendingPlayback(begin: () -> NativePlayback?): NativePlayback = NativePlayback(0L, begin = begin)

/** An inactive playback that reports a native start failure through [HapticHandle.failure]. */
internal fun failedPlayback(error: Throwable): NativePlayback = NativePlayback(0L, NativePlaybackCompletion(1).apply { completePlayer(0, error) })

/** Callback state never enters the session lock, including callbacks delivered during native start. */
internal class NativePlaybackCompletion(playerCount: Int) {
  private val lock = PlaybackLock()
  private val completed = BooleanArray(playerCount)
  private var remaining = playerCount
  private var finalizing = false
  private var playbackFailure: Throwable? = null
  private var cleanupFailure: Throwable? = null
  val failure: Throwable? get() = lock.withLock { playbackFailure ?: cleanupFailure }
  val finished = CompletableDeferred<Unit>()

  init {
    require(playerCount > 0) { "Native playback must own at least one player" }
  }

  fun recordCleanupFailure(error: Throwable) = lock.withLock {
    val failure = playbackFailure ?: cleanupFailure
    if (failure == null) {
      cleanupFailure = error
    } else if (failure !== error) {
      failure.addSuppressed(error)
    }
  }

  fun completePlayer(index: Int, error: Throwable? = null, onFinished: () -> Unit = { }) {
    val complete = lock.withLock {
      if (completed[index]) return@withLock null
      completed[index] = true
      remaining--
      if (error != null && playbackFailure == null) {
        playbackFailure = error
        cleanupFailure?.let { if (it !== error) error.addSuppressed(it) }
      }
      if (!finalizing && (playbackFailure != null || remaining == 0)) {
        finalizing = true
        Pair(true, playbackFailure)
      } else {
        null
      }
    }
    if (complete != null) {
      var failure = complete.second
      try {
        onFinished()
      } catch (cleanupError: Throwable) {
        if (failure == null) failure = cleanupError else failure.addSuppressed(cleanupError)
      }
      if (failure == null) {
        finished.complete(Unit)
      } else {
        lock.withLock { playbackFailure = failure }
        finished.completeExceptionally(failure)
      }
    }
  }
}

internal expect class PlaybackLock() {
  fun <T> withLock(action: () -> T): T
}
