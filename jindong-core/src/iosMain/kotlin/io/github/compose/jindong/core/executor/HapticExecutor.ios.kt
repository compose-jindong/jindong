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
import io.github.compose.jindong.core.model.HapticPattern
import io.github.compose.jindong.core.model.checkedTimeAdd
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_global_queue
import platform.darwin.dispatch_queue_create
import platform.posix.QOS_CLASS_USER_INITIATED
import kotlin.time.TimeSource

private val callbackQueue = dispatch_queue_create("io.github.compose.jindong.haptic-callbacks", null)

internal class DefaultIosHapticExecutor(
  private val timeSource: TimeSource = TimeSource.Monotonic,
  private val driver: IosHapticDriver = CoreHapticsDriver,
  private val realtimeDispatcher: CoroutineDispatcher = Dispatchers.Default,
  private val enqueueCallback: (() -> Unit) -> Unit = { dispatch_async(callbackQueue, it) },
  private val enqueueEngineStart: (() -> Unit) -> Unit = { start ->
    dispatch_async(dispatch_get_global_queue(QOS_CLASS_USER_INITIATED.toLong(), 0u), start)
  },
  private val scheduleIdleStop: (delayMs: Long, stop: () -> Unit) -> Unit = ::dispatchAfter,
) : HapticExecutor {
  private val sessions = PlaybackSessions(timeSource)
  private var engine: IosEngineState? = null
  private var isStartingEngine = false
  private var playbackEngine: IosEngineState? = null
  private var playingGroup: IosPlayerGroup? = null
  private var lastEngineUse = 0L

  override val isSupported: Boolean get() = driver.supportsHaptics
  override val hasAmplitudeControl: Boolean get() = isSupported

  override fun diagnose(pattern: HapticPattern): HapticPlaybackDiagnostics = plan(pattern).diagnostics

  private fun plan(pattern: HapticPattern): IosPlaybackPlan = pattern.iosPlaybackPlan(
    HapticCapabilities(isSupported = isSupported, hasAmplitudeControl = hasAmplitudeControl),
  )

  override suspend fun execute(pattern: HapticPattern) {
    currentCoroutineContext().ensureActive()
    executeAsync(pattern).awaitCompletion()
  }

  override fun executeAsync(pattern: HapticPattern): PlaybackSessions.Session = sessions.withLock {
    sessions.start { playback(pattern) }.also { if (it.isPending) startEngine() }
  }

  private fun playback(pattern: HapticPattern): NativePlayback? {
    playbackEngine = null
    val plan = plan(pattern)
    if (plan.diagnostics.backend == HapticPlaybackBackend.SILENT) return NativePlayback(pattern.durationMs.takeUnless { pattern.isEndless })
    if (plan.players.isEmpty()) return null
    val logicalDeadline = if (pattern.isEndless) {
      null
    } else {
      checkedTimeAdd(pattern.durationMs, IOS_SCHEDULING_LEAD_MS, "Core Haptics scheduling")
    }
    val play = {
      try {
        startPlayers(plan.players, logicalDeadline)
      } catch (failure: Exception) {
        discardEngine()
        failedPlayback(failure)
      }
    }
    return if (engine?.isValid == true) play() else pendingPlayback(play)
  }

  @ExperimentalJindongApi
  override fun createPlayer(): HapticPlayer = RealtimeHapticPlayer(sessions, timeSource, realtimeDispatcher, onPending = ::startEngine) { target ->
    playbackEngine = null
    if (!isSupported) return@RealtimeHapticPlayer null
    IosRealtimeOutput(target, timeSource, isEngineRunning = engine?.isValid == true) { plan ->
      val players = mutableListOf<IosHapticPlayer>()
      try {
        val playback = startPlayers(listOf(plan), IOS_REALTIME_DURATION_MS + IOS_SCHEDULING_LEAD_MS, players)
        IosRealtimeStart(playback, players.single())
      } catch (failure: Exception) {
        discardEngine()
        throw failure
      }
    }
  }

  /** Starts one player per plan together and adds each of them to [players]. */
  private fun startPlayers(
    plans: List<IosPlayerPlan>,
    logicalDeadline: Long?,
    players: MutableList<IosHapticPlayer> = mutableListOf(),
  ): NativePlayback {
    val currentEngine = checkNotNull(engine) { "Core Haptics engine is not running" }
    try {
      plans.forEach { players += currentEngine.native.createPlayer(it) }
    } catch (failure: Throwable) {
      stopPlayers(players, failure)
      throw failure
    }
    val group = IosPlayerGroup(players, plans.map { it.startOffsetMs })
    fun stopGroup() {
      try {
        group.stop()
      } catch (failure: Throwable) {
        // A finite player still ends by itself, but a looping one that refuses to stop would vibrate forever.
        if (logicalDeadline == null) {
          try {
            currentEngine.dispose()
          } catch (disposeError: Throwable) {
            failure.addSuppressed(disposeError)
          }
        }
        throw failure
      }
    }
    val completion = NativePlaybackCompletion(players.size)
    try {
      players.forEachIndexed { index, player ->
        player.onCompletion = { nativeError ->
          // Native start/stop can call back synchronously on another thread; never acquire session state here.
          enqueueCallback {
            completion.completePlayer(index, nativeError) {
              when {
                nativeError != null -> try {
                  stopGroup()
                } finally {
                  finishPlaying(group)
                }

                // Keep an endless group stoppable even if every player reports completion.
                logicalDeadline != null -> {
                  group.finish()
                  finishPlaying(group)
                }
              }
            }
          }
        }
      }
      val startTime = currentEngine.native.currentTimeSeconds + IOS_SCHEDULING_LEAD_MS / 1000.0
      group.start(startTime)
      check(currentEngine.isValid) { "Core Haptics engine stopped while starting playback" }
      playbackEngine = currentEngine
      playingGroup = group
      return NativePlayback(logicalDeadline, completion) {
        try {
          stopGroup()
        } finally {
          if (playbackEngine === currentEngine) playbackEngine = null
          finishPlaying(group)
        }
      }
    } catch (failure: Throwable) {
      try {
        stopGroup()
      } catch (stopError: Throwable) {
        failure.addSuppressed(stopError)
      }
      throw failure
    }
  }

  // The system can stop an engine before its handler tells us. A failed playback must not keep such an engine,
  // because every further attempt would fail on it and also put off its idle stop.
  private fun discardEngine() {
    val failedEngine = engine
    engine = null
    playbackEngine = null
    runCatching { failedEngine?.dispose() }
  }

  override fun release() = sessions.release {
    val oldEngine = engine
    engine = null
    playbackEngine = null
    oldEngine?.dispose()
  }

  private fun finishPlaying(group: IosPlayerGroup) = sessions.withLock {
    if (playingGroup === group) {
      playingGroup = null
      stopEngineWhenIdle()
    }
  }

  // Core Haptics' own idle stop reports through the stopped handler, which could cancel a newer playback.
  // Deciding under the session lock cannot race with one that is starting.
  private fun stopEngineWhenIdle() {
    val idleEngine = engine ?: return
    val use = ++lastEngineUse
    scheduleIdleStop(ENGINE_IDLE_STOP_DELAY_MS) {
      sessions.withLock {
        if (use == lastEngineUse && playingGroup == null && engine === idleEngine) {
          engine = null
          runCatching { idleEngine.dispose() }
        }
      }
    }
  }

  // Creating and starting an engine waits for the haptic server, so neither the caller's thread nor the
  // session lock may be held meanwhile. Whichever playback is current afterwards begins.
  private fun startEngine() {
    if (isStartingEngine) return
    isStartingEngine = true
    val staleEngine = engine
    engine = null
    enqueueEngineStart {
      var newEngine: IosEngineState? = null
      var failure: Exception? = null
      try {
        staleEngine?.dispose()
        newEngine = createStartedEngine()
      } catch (error: Exception) {
        failure = error
      }
      sessions.withLock {
        isStartingEngine = false
        if (sessions.isReleased) runCatching { newEngine?.dispose() } else engine = newEngine
        stopEngineWhenIdle()
        sessions.beginPending(failure)
      }
    }
  }

  private fun createStartedEngine(): IosEngineState {
    val newEngine = IosEngineState(driver.createEngine())
    val invalidate = {
      newEngine.invalidate()
      enqueueCallback {
        sessions.withLock {
          val ownsPlayback = playbackEngine === newEngine
          val ownsCachedEngine = engine === newEngine
          if (ownsPlayback) playbackEngine = null
          if (ownsCachedEngine) engine = null
          if (ownsPlayback) {
            sessions.cancelFromNativeCallback {
              if (ownsCachedEngine) newEngine.dispose()
            }
          } else if (ownsCachedEngine) {
            runCatching { newEngine.dispose() }
          }
        }
      }
    }
    newEngine.native.onStopped = invalidate
    newEngine.native.onReset = invalidate
    try {
      newEngine.native.start()
      check(newEngine.isValid) { "Core Haptics engine stopped during startup" }
    } catch (failure: Throwable) {
      newEngine.dispose()
      throw failure
    }
    return newEngine
  }
}

private class IosEngineState(val native: IosHapticEngine) {
  private val lock = PlaybackLock()
  private var valid = true
  private var disposed = false
  val isValid: Boolean get() = lock.withLock { valid }
  fun invalidate() = lock.withLock { valid = false }

  /** A failed stop and the failed playback behind it can both ask for this. */
  fun dispose() {
    val isFirst = lock.withLock { !disposed.also { disposed = true } }
    if (!isFirst) return
    invalidate()
    native.onStopped = { }
    native.onReset = { }
    native.dispose()
  }
}

private class IosPlayerGroup(private val players: List<IosHapticPlayer>, private val startOffsetsMs: List<Long>) {
  private val lock = PlaybackLock()
  private var stopped = false
  fun start(timeSeconds: Double) = lock.withLock {
    check(!stopped) { "Core Haptics playback ended before startup" }
    players.forEachIndexed { index, player -> player.start(timeSeconds + startOffsetsMs[index] / 1000.0) }
  }
  fun finish() {
    if (settle()) players.forEach { it.onCompletion = { } }
  }
  fun stop() {
    if (settle()) stopPlayers(players)
  }
  private fun settle(): Boolean = lock.withLock {
    if (stopped) {
      false
    } else {
      stopped = true
      true
    }
  }
}

private fun stopPlayers(players: List<IosHapticPlayer>, originalFailure: Throwable? = null) {
  var failure = originalFailure
  players.forEach { player ->
    try {
      player.onCompletion = { }
      player.stop()
    } catch (error: Throwable) {
      if (failure == null) failure = error else failure.addSuppressed(error)
    }
  }
  if (originalFailure == null) failure?.let { throw it }
}

actual fun createHapticExecutor(context: Any?, androidUsage: AndroidHapticUsage): HapticExecutor = DefaultIosHapticExecutor()
