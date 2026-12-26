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
@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package io.github.compose.jindong.core.executor

import io.github.compose.jindong.core.model.HapticPattern
import io.github.compose.jindong.core.model.ScheduledHapticEvent
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCObjectVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import platform.CoreHaptics.CHHapticEvent
import platform.CoreHaptics.CHHapticEventParameter
import platform.CoreHaptics.CHHapticEventParameterIDHapticIntensity
import platform.CoreHaptics.CHHapticEventParameterIDHapticSharpness
import platform.CoreHaptics.CHHapticEventTypeHapticContinuous
import platform.CoreHaptics.CHHapticPattern
import platform.Foundation.NSError
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_global_queue
import platform.posix.QOS_CLASS_USER_INITIATED
import kotlin.time.TimeSource

/**
 * iOS HapticExecutor implementation using Core Haptics.
 */
internal class DefaultIosHapticExecutor(
  timeSource: TimeSource = TimeSource.Monotonic,
  private val driver: IosHapticDriver = CoreHapticsDriver,
  private val enqueueEngineStart: (() -> Unit) -> Unit = { start ->
    dispatch_async(dispatch_get_global_queue(QOS_CLASS_USER_INITIATED.toLong(), 0u), start)
  },
) : HapticExecutor {

  private val sessions = PlaybackSessions(timeSource)
  private var engine: IosHapticEngine? = null
  private var isStartingEngine = false

  override val isSupported: Boolean get() = driver.supportsHaptics

  // Core Haptics renders intensity as a continuous float on supported devices; gate on support so we
  // never report amplitude control on a device that has no haptics at all (e.g. the simulator).
  override val hasAmplitudeControl: Boolean
    get() = isSupported

  override suspend fun execute(pattern: HapticPattern) {
    currentCoroutineContext().ensureActive()
    executeAsync(pattern).awaitCompletion()
  }

  override fun executeAsync(pattern: HapticPattern): PlaybackSessions.Session = sessions.withLock {
    sessions.start { playback(pattern) }.also { if (it.isPending) startEngine() }
  }

  private fun playback(pattern: HapticPattern): NativePlayback? {
    if (pattern.events.none { it.durationMs > 0L && it.intensity.value > 0f }) {
      return NativePlayback(pattern.rawSpanMs())
    }
    if (!isSupported) return null
    val hapticPattern = pattern.toCHHapticPattern() ?: return null
    // The caller may still change its event list while the engine starts.
    val durationMs = pattern.playbackDurationMs()
    val play = {
      engine?.play(hapticPattern)?.let { stop -> NativePlayback(durationMs, stop = stop) }
    }
    return if (engine != null) play() else pendingPlayback(play)
  }

  override fun release() = sessions.release {
    val oldEngine = engine
    engine = null
    oldEngine?.dispose()
  }

  // Creating and starting an engine waits for the haptic server, so neither the caller's thread nor the
  // session lock may be held meanwhile. Whichever playback is current afterwards begins.
  private fun startEngine() {
    if (isStartingEngine) return
    isStartingEngine = true
    enqueueEngineStart {
      var isStopped = false
      val newEngine = driver.createEngine()
      newEngine?.onStopped = {
        sessions.withLock {
          isStopped = true
          invalidateEngine(newEngine)
        }
      }
      val isStarted = newEngine?.start() == true
      sessions.withLock {
        isStartingEngine = false
        if (isStarted && !isStopped && !sessions.isReleased) engine = newEngine else newEngine?.dispose()
        sessions.beginPending()
      }
    }
  }

  private fun invalidateEngine(stoppedEngine: IosHapticEngine) = sessions.withLock {
    if (engine === stoppedEngine) {
      engine = null
      try {
        sessions.cancelNative()
      } finally {
        stoppedEngine.dispose()
      }
    }
  }

  // Signature is asymmetric with Android's playbackDurationMs() on purpose: playback length is derived
  // from a different input per platform (iOS = the pattern, Android = the waveform actually played).
  // Core Haptics has no compat segments, so the pattern's raw span already is its playback length.
  private fun HapticPattern.playbackDurationMs(): Long = rawSpanMs()

  internal fun HapticPattern.toCHHapticPattern(): CHHapticPattern? {
    val hapticEvents = events.filter { it.durationMs > 0L && it.intensity.value > 0f }.map { it.toCHHapticEvent() }
    if (hapticEvents.isEmpty()) return null
    return memScoped {
      val errorPtr = alloc<ObjCObjectVar<NSError?>>()
      val pattern = CHHapticPattern(
        events = hapticEvents,
        parameters = emptyList<Any>(),
        error = errorPtr.ptr,
      )
      if (errorPtr.value != null) null else pattern
    }
  }

  private fun ScheduledHapticEvent.toCHHapticEvent(): CHHapticEvent {
    val relativeTime = startTimeMs / 1000.0
    val duration = durationMs / 1000.0

    val intensityEventParameter = CHHapticEventParameter(
      parameterID = CHHapticEventParameterIDHapticIntensity,
      value = intensity.value,
    )

    val sharpness = iosParameters?.sharpness ?: DEFAULT_SHARPNESS
    val sharpnessEventParameter = CHHapticEventParameter(
      parameterID = CHHapticEventParameterIDHapticSharpness,
      value = sharpness,
    )

    return CHHapticEvent(
      eventType = CHHapticEventTypeHapticContinuous,
      parameters = listOf(intensityEventParameter, sharpnessEventParameter),
      relativeTime = relativeTime,
      duration = duration,
    )
  }

  companion object {
    private const val DEFAULT_SHARPNESS = 0.5f
  }
}

/**
 * Creates an iOS-specific [HapticExecutor].
 *
 * @param context Not used on iOS, can be null
 * @return IosHapticExecutor implementation
 */
actual fun createHapticExecutor(context: Any?): HapticExecutor = DefaultIosHapticExecutor()

/** Creates an iOS-specific [HapticExecutor]. iOS has no equivalent of [usage], so it has no effect. */
actual fun createHapticExecutor(context: Any?, usage: HapticUsage): HapticExecutor = DefaultIosHapticExecutor()
