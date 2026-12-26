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

import io.github.compose.jindong.core.ExperimentalJindongApi
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.concurrent.Volatile
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

// Long enough to hold a finished pull in place, short enough to bound a vibration the app forgot.
internal val REALTIME_IDLE_LIMIT: Duration = 10.seconds

/**
 * Runs each playback as a [PlaybackSessions] session, so it follows the same ownership as patterns.
 *
 * One coroutine per [start] sends the latest target to the native side. [update] never takes the
 * session lock because a native call can hold it for milliseconds.
 */
@OptIn(ExperimentalJindongApi::class)
internal class RealtimeHapticPlayer(
  private val sessions: PlaybackSessions,
  private val timeSource: TimeSource,
  private val dispatcher: CoroutineDispatcher,
  private val onPending: () -> Unit = { },
  private val openOutput: (RealtimeTarget) -> RealtimeOutput?,
) : HapticPlayer {
  @Volatile
  private var playback: Playback? = null

  @Volatile
  private var startFailure: Throwable? = null

  override val failure: Throwable? get() = playback?.let { it.failure ?: it.session.failure } ?: startFailure
  override val isActive: Boolean get() = playback?.session?.isActive == true

  override fun start(intensity: Float, sharpness: Float) {
    val target = targetOf(intensity, sharpness) ?: return
    sessions.withLock {
      playback = null
      startFailure = null
      try {
        playback = open(target)
      } catch (error: Exception) {
        startFailure = error
      }
    }
  }

  override fun update(intensity: Float, sharpness: Float) {
    val current = playback ?: return
    current.target = targetOf(intensity, sharpness) ?: return
    current.updates.trySend(Unit)
  }

  override fun stop() = sessions.withLock { playback?.end() ?: Unit }

  private fun targetOf(intensity: Float, sharpness: Float): RealtimeTarget? {
    if (intensity.isNaN() || sharpness.isNaN()) return null
    return RealtimeTarget(intensity.coerceIn(0f, 1f), sharpness.coerceIn(0f, 1f), timeSource.markNow())
  }

  private fun open(target: RealtimeTarget): Playback? {
    val job = Job()
    var opened: RealtimeOutput? = null
    val session = sessions.start {
      val native = openOutput(target).also { opened = it }?.playback ?: return@start null
      native.cancelling(job)
    }
    val output = opened ?: return null
    return Playback(target, session, output).also { playback ->
      CoroutineScope(dispatcher + job).launch { playback.run() }
      if (session.isPending) onPending()
    }
  }

  private fun NativePlayback.cancelling(job: Job): NativePlayback = NativePlayback(
    durationMs,
    completion,
    begin?.let { begin -> { begin()?.cancelling(job) } },
  ) {
    job.cancel()
    stop?.invoke()
  }

  private inner class Playback(
    @Volatile var target: RealtimeTarget,
    val session: PlaybackSessions.Session,
    private val output: RealtimeOutput,
  ) {
    val updates = Channel<Unit>(Channel.CONFLATED)

    @Volatile
    var failure: Throwable? = null
      private set

    suspend fun run() {
      var changed = true
      while (true) {
        if (changed) delay(output.minUpdateInterval)
        withTimeoutOrNull(minOf(REALTIME_IDLE_LIMIT - target.requestedAt.elapsedNow(), output.refreshIn)) { updates.receive() }
        changed = sessions.withLock { applyTarget() } ?: return
      }
    }

    /** Returns null when the playback has ended. The session check keeps a stale loop off the motor. */
    private fun applyTarget(): Boolean? {
      val latest = target
      if (session.isActive && latest.requestedAt.elapsedNow() < REALTIME_IDLE_LIMIT) {
        try {
          return output.update(latest)
        } catch (_: CancellationException) {
          // A newer playback owns the motor, which is not a failure.
        } catch (error: Exception) {
          failure = error
        }
      }
      end()
      return null
    }

    fun end() {
      try {
        session.cancel()
      } catch (error: Exception) {
        val first = failure
        if (first == null) {
          failure = error
        } else if (first !== error) {
          first.addSuppressed(error)
        }
      }
    }
  }
}
