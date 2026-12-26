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

import io.github.compose.jindong.core.model.HapticControlPoint
import io.github.compose.jindong.core.model.HapticEventType
import io.github.compose.jindong.core.model.HapticPattern
import io.github.compose.jindong.core.model.ScheduledHapticEvent
import io.github.compose.jindong.core.model.checkedEventCount
import io.github.compose.jindong.core.model.checkedTimeAdd

internal const val IOS_SCHEDULING_LEAD_MS: Long = 10L
internal const val MAX_CONTINUOUS_DURATION_MS: Long = 30_000L

internal data class IosPlannedEvent(
  val startTimeMs: Long,
  val durationMs: Long,
  val eventType: HapticEventType,
  val intensity: Float,
  val sharpness: Float,
)

internal enum class IosCurveParameter { INTENSITY, SHARPNESS }

internal data class IosPlannedCurve(
  val parameter: IosCurveParameter,
  val startTimeMs: Long,
  val points: List<HapticControlPoint>,
)

/**
 * Event times are relative to the player's own start, [startOffsetMs] after the playback start.
 * A player with [loopMs] repeats that much of its timeline, including silence after the last event.
 */
internal data class IosPlayerPlan(
  val events: List<IosPlannedEvent>,
  val curves: List<IosPlannedCurve> = emptyList(),
  val initialControls: IosHapticControls? = null,
  val startOffsetMs: Long = 0L,
  val loopMs: Long? = null,
)

internal data class IosPlaybackPlan(
  val players: List<IosPlayerPlan>,
  val diagnostics: HapticPlaybackDiagnostics,
)

internal fun HapticPattern.iosPlaybackPlan(capabilities: HapticDeviceCapabilities): IosPlaybackPlan {
  val audible = events.filter { event ->
    (event.eventType == HapticEventType.TRANSIENT || event.durationMs > 0L) &&
      (event.intensityCurve?.points?.any { it.value > 0f } ?: (event.intensity.value > 0f))
  }
  if (audible.isEmpty() || !capabilities.supportsHaptics) {
    return IosPlaybackPlan(
      emptyList(),
      HapticPlaybackDiagnostics(
        backend = if (audible.isEmpty()) HapticPlaybackBackend.SILENT else HapticPlaybackBackend.UNSUPPORTED,
        capabilities = capabilities,
        logicalDurationMs = durationMs,
        estimatedNativeDurationMs = 0L,
        unsupportedReason = if (audible.isEmpty()) null else "Core Haptics is unavailable on this device",
      ),
    )
  }

  val approximations = mutableListOf<HapticApproximation>()
  approximations.report(HapticApproximationKind.TimingShifted, "Core Haptics schedules playback 10 ms ahead on the engine clock")
  val nativeEvents = audible.sumOf { it.nativePartCount() }
  checkedEventCount(nativeEvents, "Core Haptics native events")
  if (nativeEvents > audible.size) {
    approximations.report(HapticApproximationKind.OutputInterrupted, "Continuous events over 30 seconds are split; the actuator may retrigger at boundaries")
  }
  val loopStart = loopStartMs
  val players = if (loopStart == null) audible.toPlayers() else endlessPlayers(audible, loopStart)
  if (audible.any { it.eventType == HapticEventType.TRANSIENT }) {
    approximations.report(HapticApproximationKind.TransientShaped, "Transient pulse duration is hardware-defined; native duration estimates use the onset")
  }
  val nativeEnd = audible.maxOf { it.startTimeMs + it.durationMs }
  return IosPlaybackPlan(
    players,
    HapticPlaybackDiagnostics(
      backend = HapticPlaybackBackend.IOS_CORE_HAPTICS,
      capabilities = capabilities,
      logicalDurationMs = durationMs,
      estimatedNativeDurationMs = checkedTimeAdd(nativeEnd, IOS_SCHEDULING_LEAD_MS, "Core Haptics scheduling"),
      approximations = approximations,
    ),
  )
}

/** The intro plays once on its own players, because a Core Haptics player always loops back to its beginning. */
private fun HapticPattern.endlessPlayers(audible: List<ScheduledHapticEvent>, loopStartMs: Long): List<IosPlayerPlan> {
  val lapMs = durationMs - loopStartMs
  val (intro, lap) = audible.partition { it.startTimeMs < loopStartMs }
  val (onLoopEnd, body) = lap.partition { it.startTimeMs == durationMs }
  if (onLoopEnd.isEmpty()) {
    return intro.toPlayers() + lap.map { it.shifted(-loopStartMs) }.toPlayers(loopStartMs, lapMs)
  }
  // The loop end is also the start of the next lap, so a transient there leads every lap after the first.
  // The first lap then differs and plays with the intro.
  val laterLap = onLoopEnd.map { it.shifted(-durationMs) } + body.map { it.shifted(-loopStartMs) }
  return (intro + body).toPlayers() + laterLap.toPlayers(durationMs, lapMs)
}

private fun ScheduledHapticEvent.shifted(offsetMs: Long): ScheduledHapticEvent = copy(startTimeMs = startTimeMs + offsetMs)

private fun ScheduledHapticEvent.nativePartCount(): Long = if (durationMs == 0L) 1L else (durationMs - 1L) / MAX_CONTINUOUS_DURATION_MS + 1L

/** Constant events share a player. Each curved event gets its own, so its controls affect nothing else. */
private fun List<ScheduledHapticEvent>.toPlayers(startOffsetMs: Long = 0L, loopMs: Long? = null): List<IosPlayerPlan> {
  val (constant, curved) = withIndex().partition { it.value.intensityCurve == null && it.value.sharpnessCurve == null }
  val players = curved.map { (index, event) ->
    index to IosPlayerPlan(event.nativeEvents(), event.plannedCurves(), startOffsetMs = startOffsetMs, loopMs = loopMs)
  }.toMutableList()
  if (constant.isNotEmpty()) {
    players += constant.first().index to
      IosPlayerPlan(constant.flatMap { it.value.nativeEvents() }, startOffsetMs = startOffsetMs, loopMs = loopMs)
  }
  return players.sortedBy { it.first }.map { it.second }
}

private fun ScheduledHapticEvent.nativeEvents(): List<IosPlannedEvent> = List(nativePartCount().toInt()) { part ->
  val offset = part * MAX_CONTINUOUS_DURATION_MS
  IosPlannedEvent(
    startTimeMs = startTimeMs + offset,
    durationMs = minOf(durationMs - offset, MAX_CONTINUOUS_DURATION_MS),
    eventType = eventType,
    intensity = if (intensityCurve == null) intensity.value else 1f,
    sharpness = if (sharpnessCurve == null) sharpness else 0f,
  )
}

private fun ScheduledHapticEvent.plannedCurves(): List<IosPlannedCurve> = buildList {
  intensityCurve?.let { add(IosPlannedCurve(IosCurveParameter.INTENSITY, startTimeMs, it.points)) }
  sharpnessCurve?.let { add(IosPlannedCurve(IosCurveParameter.SHARPNESS, startTimeMs, it.points)) }
}
