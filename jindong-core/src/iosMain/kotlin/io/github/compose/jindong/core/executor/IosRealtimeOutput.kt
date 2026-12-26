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

// Core Haptics has no open-ended haptic event, so one pattern chains events of the maximum length.
private const val EVENT_COUNT = 20
internal const val IOS_REALTIME_DURATION_MS: Long = EVENT_COUNT * MAX_CONTINUOUS_DURATION_MS

/** Changes a running Core Haptics player with dynamic parameters. */
internal class IosRealtimeOutput(
  initial: RealtimeTarget,
  override val playback: NativePlayback,
  private val player: IosHapticPlayer,
) : RealtimeOutput {
  private var sent = initial.toControls()

  // About one display frame. It must exceed the scheduling lead: the pattern applies its initial
  // values when it starts and would overwrite an update sent before that.
  override val minUpdateInterval: Duration get() = 16.milliseconds

  override fun update(target: RealtimeTarget): Boolean {
    val next = target.toControls()
    if (next == sent) return false
    player.sendControls(next)
    sent = next
    return true
  }
}

internal fun RealtimeTarget.toControls(): IosHapticControls = IosHapticControls(intensity, sharpness)

internal fun RealtimeTarget.toIosPlayerPlan(): IosPlayerPlan = IosPlayerPlan(
  events = List(EVENT_COUNT) {
    IosPlannedEvent(it * MAX_CONTINUOUS_DURATION_MS, MAX_CONTINUOUS_DURATION_MS, HapticEventType.CONTINUOUS, intensity = 1f, sharpness = 0f)
  },
  initialControls = toControls(),
)
