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

import kotlin.math.abs
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource

// Starting an effect cancels the running one, and a motor needs tens of milliseconds to settle.
// Provisional: chosen without measurements on physical devices.
internal val ANDROID_REALTIME_MIN_INTERVAL: Duration = 50.milliseconds

// Each effect ends by itself even if the process stalls. It outlasts the idle limit so that a finger
// held still does not cause a restart just before that limit.
internal val ANDROID_REALTIME_EFFECT_DURATION: Duration = 15.seconds

// Replace an effect that is still needed before it runs out.
private val REFRESH_MARGIN = 100.milliseconds

// 1/20 = 5% of the playing amplitude. Relative, because a fixed step is large for a weak vibration.
private const val MIN_CHANGE_DIVISOR = 20

/** Emulates live updates by replacing constant-amplitude effects. */
internal class AndroidRealtimeOutput(
  initial: RealtimeTarget,
  private val hasAmplitudeControl: Boolean,
  private val timeSource: TimeSource,
  private val motor: AndroidRealtimeMotor,
) : RealtimeOutput {
  private var amplitude = 0
  private var effectStart: TimeMark? = null

  // The player ends the session at the idle limit, so the session itself has no deadline.
  override val playback = NativePlayback(Long.MAX_VALUE, stop = motor::silence)
  override val minUpdateInterval: Duration get() = ANDROID_REALTIME_MIN_INTERVAL
  override val refreshIn: Duration
    get() = effectStart?.let { ANDROID_REALTIME_EFFECT_DURATION - REFRESH_MARGIN - it.elapsedNow() } ?: Duration.INFINITE

  init {
    update(initial)
  }

  override fun update(target: RealtimeTarget): Boolean {
    val next = amplitudeOf(target.intensity)
    if (!isNoticeable(next) && refreshIn > Duration.ZERO) return false
    if (next == 0) {
      motor.silence()
      effectStart = null
    } else {
      motor.vibrate(next, ANDROID_REALTIME_EFFECT_DURATION.inWholeMilliseconds)
      effectStart = timeSource.markNow()
    }
    amplitude = next
    return true
  }

  private fun amplitudeOf(intensity: Float): Int = when {
    intensity == 0f -> 0
    !hasAmplitudeControl -> 255
    else -> (intensity * 255).toInt().coerceIn(1, 255)
  }

  // Compares with the playing amplitude, not the last request, so a slow drag cannot drift away.
  private fun isNoticeable(next: Int): Boolean = when {
    next == amplitude -> false
    next == 0 || amplitude == 0 -> true
    else -> abs(next - amplitude) * MIN_CHANGE_DIVISOR >= amplitude
  }
}
