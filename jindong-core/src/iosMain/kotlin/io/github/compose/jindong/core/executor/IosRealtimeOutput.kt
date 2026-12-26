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

import io.github.compose.jindong.core.model.HapticEventType
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource

// Core Haptics has no open-ended haptic event, so one pattern chains events of the maximum length.
private const val EVENT_COUNT = 20
internal const val IOS_REALTIME_DURATION_MS: Long = EVENT_COUNT * MAX_CONTINUOUS_DURATION_MS

// About one display frame. It must exceed the scheduling lead: the pattern applies its initial values
// when it starts and would overwrite an update sent before that.
private val MIN_UPDATE_INTERVAL: Duration = 16.milliseconds

internal class IosRealtimeStart(val playback: NativePlayback, val player: IosHapticPlayer)

/**
 * Changes a running Core Haptics player with dynamic parameters. While the engine is still starting,
 * it only remembers the latest target, which [startPlayer] then begins with.
 */
internal class IosRealtimeOutput(
  initial: RealtimeTarget,
  private val timeSource: TimeSource,
  isEngineRunning: Boolean,
  private val startPlayer: (IosPlayerPlan) -> IosRealtimeStart,
) : RealtimeOutput {
  private var latest = initial
  private var sent = initial.toControls()
  private var player: IosHapticPlayer? = null
  private var startedAt: TimeMark? = null

  override val playback: NativePlayback = if (isEngineRunning) {
    begin()
  } else {
    pendingPlayback {
      try {
        begin()
      } catch (failure: Exception) {
        failedPlayback(failure)
      }
    }
  }

  override val minUpdateInterval: Duration get() = MIN_UPDATE_INTERVAL

  override val refreshIn: Duration
    get() = startedAt?.takeIf { latest.toControls() != sent }
      ?.let { (MIN_UPDATE_INTERVAL - it.elapsedNow()).coerceAtLeast(Duration.ZERO) }
      ?: Duration.INFINITE

  override fun update(target: RealtimeTarget): Boolean {
    latest = target
    val next = target.toControls()
    val start = startedAt ?: return false
    if (next == sent || start.elapsedNow() < MIN_UPDATE_INTERVAL) return false
    player?.sendControls(next)
    sent = next
    return true
  }

  private fun begin(): NativePlayback {
    val started = startPlayer(latest.toIosPlayerPlan())
    player = started.player
    sent = latest.toControls()
    startedAt = timeSource.markNow()
    return started.playback
  }
}

internal fun RealtimeTarget.toControls(): IosHapticControls = IosHapticControls(intensity, sharpness)

internal fun RealtimeTarget.toIosPlayerPlan(): IosPlayerPlan = IosPlayerPlan(
  events = List(EVENT_COUNT) {
    IosPlannedEvent(it * MAX_CONTINUOUS_DURATION_MS, MAX_CONTINUOUS_DURATION_MS, HapticEventType.CONTINUOUS, intensity = 1f, sharpness = 0f)
  },
  initialControls = toControls(),
)
