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
import io.github.compose.jindong.core.model.HapticCurve
import io.github.compose.jindong.core.model.HapticEventType
import io.github.compose.jindong.core.model.HapticPattern
import io.github.compose.jindong.core.model.ScheduledHapticEvent
import io.github.compose.jindong.core.model.checkedTimeAdd
import io.github.compose.jindong.core.model.checkedTimeMultiply
import kotlin.math.abs

internal data class AndroidEnvelopeLimits(
  val maxControlPoints: Int,
  val minSegmentMs: Long,
  val maxSegmentMs: Long,
  val maxDurationMs: Long,
)

internal enum class AndroidPrimitive(val id: Int) {
  CLICK(1),
  TICK(7),
  LOW_TICK(8),
}

internal data class AndroidPlaybackCapabilities(
  val apiLevel: Int,
  val device: HapticCapabilities,
  val supportsEnvelopeEffects: Boolean = false,
  val envelopeLimits: AndroidEnvelopeLimits? = null,
  val primitiveDurationsMs: Map<AndroidPrimitive, Int> = emptyMap(),
)

internal data class AndroidEnvelopePoint(val timeMs: Long, val intensity: Float, val sharpness: Float)
internal data class AndroidPrimitiveStep(val primitive: AndroidPrimitive, val scale: Float, val delayMs: Int)

// SDK 36 parcels 512 StepSegments in about 47 KiB, leaving room below Binder's suggested 64 KiB.
internal const val MAX_ANDROID_WAVEFORM_SEGMENTS = 512

/**
 * Vibrator drivers refuse a composition with a longer pause before a primitive, and the system then drops the
 * whole vibration without an error. Apps cannot read the limit of a device. This is the one of the AOSP driver.
 */
internal const val MAX_PRIMITIVE_DELAY_MS = 1_000L

internal data class AndroidPlaybackPlan(
  val diagnostics: HapticPlaybackDiagnostics,
  val envelope: List<AndroidEnvelopePoint> = emptyList(),
  val primitives: List<AndroidPrimitiveStep> = emptyList(),
  val waveform: AndroidWaveform? = null,
)

/** [repeatIndex] is the segment that starts each lap, or -1 to play once. */
internal data class AndroidWaveform(val timings: LongArray, val amplitudes: IntArray, val repeatIndex: Int = -1) {
  val durationMs: Long = timings.fold(0L) { total, timing -> checkedTimeAdd(total, timing, "native waveform duration") }

  override fun equals(other: Any?): Boolean = other is AndroidWaveform &&
    timings.contentEquals(other.timings) && amplitudes.contentEquals(other.amplitudes) && repeatIndex == other.repeatIndex

  override fun hashCode(): Int = 31 * (31 * timings.contentHashCode() + amplitudes.contentHashCode()) + repeatIndex
}

/** Selects one native effect for the whole timeline, with no platform calls or coroutine timers. */
internal fun planAndroidPlayback(pattern: HapticPattern, capabilities: AndroidPlaybackCapabilities): AndroidPlaybackPlan {
  try {
    return buildAndroidPlaybackPlan(pattern, capabilities)
  } catch (limit: HapticPlanningLimitException) {
    return AndroidPlaybackPlan(
      HapticPlaybackDiagnostics(
        HapticPlaybackBackend.UNSUPPORTED,
        capabilities.device,
        pattern.durationMs,
        0L,
        unsupportedReason = limit.message,
      ),
    )
  }
}

private fun buildAndroidPlaybackPlan(pattern: HapticPattern, capabilities: AndroidPlaybackCapabilities): AndroidPlaybackPlan {
  val audible = pattern.events.filter { it.isAudible() }
  fun diagnostics(backend: HapticPlaybackBackend, nativeDuration: Long = 0L, approximations: List<HapticApproximation> = emptyList(), reason: String? = null) = HapticPlaybackDiagnostics(backend, capabilities.device, pattern.durationMs, nativeDuration, approximations, reason)

  if (audible.isEmpty()) return AndroidPlaybackPlan(diagnostics(HapticPlaybackBackend.SILENT))
  if (!capabilities.device.isSupported) {
    return AndroidPlaybackPlan(diagnostics(HapticPlaybackBackend.UNSUPPORTED, reason = "Device has no vibrator"))
  }

  val approximations = mutableListOf<HapticApproximation>()
  val hasTransients = audible.any { it.eventType == HapticEventType.TRANSIENT }
  val hasCurves = pattern.events.any { it.intensityCurve != null || it.sharpnessCurve != null }
  if (hasOverlap(audible)) {
    approximations.report(HapticApproximationKind.OverlapMerged, "Overlaps use maximum intensity; the winning event supplies sharpness.")
    if (hasCurves) approximations.report(HapticApproximationKind.TimingShifted, "Overlapping curve crossings use a millisecond grid (at most 1 ms timing error).")
  }

  if (pattern.isEndless) {
    approximations.report(HapticApproximationKind.BackendFallback, "Endless playback always uses a repeating waveform, not envelope or primitive effects.")
  }

  if (!pattern.isEndless && capabilities.apiLevel >= 36 && capabilities.supportsEnvelopeEffects) {
    val envelope = try {
      envelopePoints(pattern, capabilities.envelopeLimits, approximations)
    } catch (limit: HapticPlanningLimitException) {
      approximations.report(HapticApproximationKind.BackendFallback, "Envelope candidate rejected: ${limit.message}. Trying another native path.")
      null
    }
    if (envelope != null) {
      if (hasTransients) {
        approximations.report(HapticApproximationKind.TransientShaped, "Transients use triangular envelope pulses; peaks occur ${capabilities.envelopeLimits!!.minSegmentMs} ms after requested onsets.")
      }
      return AndroidPlaybackPlan(diagnostics(HapticPlaybackBackend.ANDROID_ENVELOPE, envelope.last().timeMs, approximations), envelope = envelope)
    }
    approximations.report(HapticApproximationKind.BackendFallback, "Envelope start/end, device point/time, or planning limits require fallback; no logical time was added.")
  }

  if (!pattern.isEndless && capabilities.apiLevel >= 31 && audible.all { it.eventType == HapticEventType.TRANSIENT }) {
    val primitives = primitiveSteps(audible, capabilities.primitiveDurationsMs)
    if (primitives != null) {
      val last = audible.maxBy { it.startTimeMs }
      val duration = checkedTimeAdd(last.startTimeMs, capabilities.primitiveDurationsMs.getValue(primitiveFor(last.sharpness)).toLong(), "native primitive duration")
      approximations.report(HapticApproximationKind.SharpnessQuantized, "Sharpness is approximated by LOW_TICK below 1/3, CLICK below 2/3, and TICK otherwise; these are categorical textures.")
      approximations.report(HapticApproximationKind.TransientShaped, "Each transient plays a device-defined primitive, so the device decides its pulse length and shape.")
      if (duration > pattern.durationMs) approximations.report(HapticApproximationKind.DurationExtended, "Native primitive tails extend playback by ${duration - pattern.durationMs} ms beyond logical duration.")
      return AndroidPlaybackPlan(diagnostics(HapticPlaybackBackend.ANDROID_PRIMITIVES, duration, approximations), primitives = primitives)
    }
    approximations.report(HapticApproximationKind.BackendFallback, "Primitive support, duration, or spacing constraints require waveform fallback; requested onsets are preserved.")
  }

  val pulseEvents = waveformEvents(pattern.loopStartMs?.let { pattern.eventsOverThreeLaps(it) } ?: pattern.events)
  if (hasTransients && hasOverlap(pulseEvents.filter { it.isAudible() }) && !hasOverlap(audible)) {
    approximations.report(HapticApproximationKind.OverlapMerged, "Transient waveform pulse widths overlap other events; maximum intensity composes their output.")
  }
  val serial = mergeToSerial(pulseEvents).let { if (pattern.isEndless) it.coveringLastLap(pattern) else it }
  val segments = if (capabilities.device.hasAmplitudeControl && !hasCurves) insertFallRamps(serial) else serial
  if (segments != serial) approximations.report(HapticApproximationKind.DurationExtended, "Legacy fall-ramp compatibility borrows up to 8 ms from following gaps.")
  if (hasTransients) approximations.report(HapticApproximationKind.TransientShaped, "Transients use waveform pulses of at most 10 ms, shortened at the next transient onset.")
  approximations.report(HapticApproximationKind.SharpnessLost, "Waveform playback drops sharpness.")
  if (!capabilities.device.hasAmplitudeControl) approximations.report(HapticApproximationKind.AmplitudeLost, "No amplitude control: every positive intensity is approximated as ON at full amplitude.")
  val loopStart = pattern.loopStartMs
  val lapStarts = if (loopStart == null) emptyList() else List(3) { loopStart + it * (pattern.durationMs - loopStart) }
  val waveform = sampledWaveform(segments.splitAt(lapStarts), capabilities.device.hasAmplitudeControl, approximations, lapStarts)
  if (waveform == null) return AndroidPlaybackPlan(diagnostics(HapticPlaybackBackend.SILENT))
  if (loopStart != null) {
    var looped = waveform.loopedAt(loopStart, pattern.durationMs - loopStart)
    if (capabilities.apiLevel < 29 && looped.neverTurnsOffAfterIntro()) {
      looped = looped.withOffBeforeLoop()
      approximations.report(HapticApproximationKind.OutputInterrupted, "The last 1 ms before the loop is silent once, because Android 9 and older cannot stop a waveform that enters a loop with no silence.")
    }
    if (looped.timings.size > MAX_ANDROID_WAVEFORM_SEGMENTS) {
      throw HapticPlanningLimitException("Android waveform exceeds $MAX_ANDROID_WAVEFORM_SEGMENTS Binder transport segments")
    }
    return AndroidPlaybackPlan(diagnostics(HapticPlaybackBackend.ANDROID_WAVEFORM, pattern.durationMs, approximations), waveform = looped)
  }
  val timings = waveform.timings.toMutableList()
  val amplitudes = waveform.amplitudes.toMutableList()
  // Keep the existing single-step recognition primer, but never re-energize a curve's zero ending.
  val primer = pattern.events.size == 1 && audible.single().intensityCurve == null && amplitudes.last() > 0
  if (primer) {
    timings += listOf(1L, 1L)
    amplitudes += listOf(0, if (capabilities.device.hasAmplitudeControl) 1 else 255)
  }
  val vibrationEndMs = timings.take(amplitudes.indexOfLast { it > 0 } + 1).sum()
  timings += 1L
  amplitudes += 0
  if (timings.size > MAX_ANDROID_WAVEFORM_SEGMENTS) {
    throw HapticPlanningLimitException("Android waveform exceeds $MAX_ANDROID_WAVEFORM_SEGMENTS Binder transport segments")
  }
  val compatible = AndroidWaveform(timings.toLongArray(), amplitudes.toIntArray())
  if (primer) approximations.report(HapticApproximationKind.DurationExtended, "Device compatibility adds a 1 ms recognition pulse, 1 ms after the event.")
  if (vibrationEndMs > pattern.durationMs) approximations.report(HapticApproximationKind.DurationExtended, "Vibration ends ${vibrationEndMs - pattern.durationMs} ms after logical duration.")
  return AndroidPlaybackPlan(diagnostics(HapticPlaybackBackend.ANDROID_WAVEFORM, compatible.durationMs, approximations), waveform = compatible)
}

private fun ScheduledHapticEvent.isAudible(): Boolean = when (eventType) {
  HapticEventType.TRANSIENT -> intensity.value > 0f
  HapticEventType.CONTINUOUS -> durationMs > 0L && (intensityCurve?.points?.any { it.value > 0f } ?: (intensity.value > 0f))
}

private fun hasOverlap(events: List<ScheduledHapticEvent>): Boolean {
  var latestEnd = -1L
  var latestStart = -1L
  for (event in events.sortedBy { it.startTimeMs }) {
    if (event.startTimeMs < latestEnd || event.startTimeMs == latestStart) return true
    latestStart = event.startTimeMs
    latestEnd = maxOf(latestEnd, event.startTimeMs + event.durationMs)
  }
  return false
}

private fun envelopePoints(pattern: HapticPattern, limits: AndroidEnvelopeLimits?, approximations: MutableList<HapticApproximation>): List<AndroidEnvelopePoint>? {
  if (limits == null || limits.maxControlPoints <= 0 || limits.minSegmentMs <= 0L || limits.maxSegmentMs < limits.minSegmentMs || limits.maxDurationMs <= 0L) return null
  if (limits.minSegmentMs > Long.MAX_VALUE / 2L) return null
  val pulseWidth = limits.minSegmentMs * 2L
  val events = pattern.events.map { event ->
    if (event.eventType != HapticEventType.TRANSIENT || event.intensity.value == 0f) return@map event
    if (pattern.durationMs - event.startTimeMs < pulseWidth) return null
    event.copy(
      durationMs = pulseWidth,
      eventType = HapticEventType.CONTINUOUS,
      intensityCurve = HapticCurve(
        listOf(HapticControlPoint(0L, 0f), HapticControlPoint(limits.minSegmentMs, event.intensity.value), HapticControlPoint(pulseWidth, 0f)),
      ),
    )
  }
  val serial = mergeToSerial(events)
  if (serial.isEmpty() || serial.first().intensity != 0f || serial.last().endIntensity != 0f) return null
  val nextSharpness = FloatArray(serial.size)
  var following = serial.last().endSharpness
  for (index in serial.indices.reversed()) {
    val segment = serial[index]
    if (segment.intensity > 0f || segment.endIntensity > 0f) following = segment.sharpness
    nextSharpness[index] = following
  }
  val points = mutableListOf<AndroidEnvelopePoint>()
  var previousSharpness = nextSharpness.first()
  for ((index, segment) in serial.withIndex()) {
    val silent = segment.intensity == 0f && segment.endIntensity == 0f
    val startSharpness = if (silent) previousSharpness else segment.sharpness
    val endSharpness = if (silent) nextSharpness[index] else segment.endSharpness
    val start = AndroidEnvelopePoint(segment.startTimeMs, segment.intensity, startSharpness)
    if (points.isEmpty()) {
      points += start
    } else if (points.last() != start) {
      return null
    }
    points += AndroidEnvelopePoint(segment.startTimeMs + segment.durationMs, segment.endIntensity, endSharpness)
    previousSharpness = endSharpness
    while (points.size >= 3 && collinear(points[points.size - 3], points[points.size - 2], points.last())) points.removeAt(points.size - 2)
  }
  if (points.last().timeMs > limits.maxDurationMs) return null
  val bounded = mutableListOf(points.first())
  for ((start, end) in points.zipWithNext()) {
    val duration = end.timeMs - start.timeMs
    val count = (duration - 1L) / limits.maxSegmentMs + 1L
    if (count > limits.maxControlPoints - bounded.size + 1L || duration / count < limits.minSegmentMs) return null
    for (index in 1..count.toInt()) {
      val offset = duration / count * index + (duration % count * index) / count
      val fraction = offset.toDouble() / duration
      bounded += AndroidEnvelopePoint(start.timeMs + offset, interpolate(start.intensity, end.intensity, fraction), interpolate(start.sharpness, end.sharpness, fraction))
    }
  }
  if (hasOverlap(events.filter { it.isAudible() }) && !hasOverlap(pattern.events.filter { it.isAudible() })) {
    approximations.report(HapticApproximationKind.OverlapMerged, "Transient envelope pulse widths overlap other events; maximum intensity composes their output.")
    approximations.report(HapticApproximationKind.TimingShifted, "Pulse curve crossings use a millisecond grid (at most 1 ms timing error).")
  }
  return bounded
}

private fun collinear(first: AndroidEnvelopePoint, middle: AndroidEnvelopePoint, last: AndroidEnvelopePoint): Boolean {
  val left = (middle.timeMs - first.timeMs).toDouble()
  val whole = (last.timeMs - first.timeMs).toDouble()
  return (middle.intensity.toDouble() - first.intensity) * whole == (last.intensity.toDouble() - first.intensity) * left &&
    (middle.sharpness.toDouble() - first.sharpness) * whole == (last.sharpness.toDouble() - first.sharpness) * left
}

internal fun primitiveFor(sharpness: Float): AndroidPrimitive = when {
  sharpness < 1f / 3f -> AndroidPrimitive.LOW_TICK
  sharpness < 2f / 3f -> AndroidPrimitive.CLICK
  else -> AndroidPrimitive.TICK
}

private fun primitiveSteps(events: List<ScheduledHapticEvent>, durations: Map<AndroidPrimitive, Int>): List<AndroidPrimitiveStep>? {
  val result = mutableListOf<AndroidPrimitiveStep>()
  var previousEnd = 0L
  for (event in events.sortedBy { it.startTimeMs }) {
    val primitive = primitiveFor(event.sharpness)
    val duration = durations[primitive]?.takeIf { it > 0 } ?: return null
    val delay = event.startTimeMs - previousEnd
    if (delay !in 0L..MAX_PRIMITIVE_DELAY_MS) return null
    result += AndroidPrimitiveStep(primitive, event.intensity.value, delay.toInt())
    previousEnd = checkedTimeAdd(event.startTimeMs, duration.toLong(), "native primitive end")
  }
  return result
}

private fun waveformEvents(events: List<ScheduledHapticEvent>): List<ScheduledHapticEvent> {
  val starts = events.filter { it.eventType == HapticEventType.TRANSIENT && it.intensity.value > 0f }.map { it.startTimeMs }.distinct().sorted()
  val widths = starts.mapIndexed { index, start -> start to minOf(10L, starts.getOrNull(index + 1)?.minus(start) ?: 10L) }.toMap()
  return events.map { event ->
    if (event.eventType == HapticEventType.TRANSIENT && event.intensity.value > 0f) {
      event.copy(durationMs = widths.getValue(event.startTimeMs), eventType = HapticEventType.CONTINUOUS)
    } else {
      event
    }
  }
}

/**
 * Unrolls the loop so that pulses and fall ramps crossing a lap boundary render as they do in steady state.
 * The second lap has real neighbors on both sides; the third only supplies its right one.
 */
private fun HapticPattern.eventsOverThreeLaps(loopStartMs: Long): List<ScheduledHapticEvent> {
  val lapMs = durationMs - loopStartMs
  checkedTimeAdd(durationMs, checkedTimeMultiply(lapMs, 2, "unrolled laps"), "unrolled laps")
  val lap = events.filter { it.startTimeMs >= loopStartMs }
  return events + (1..2).flatMap { index -> lap.map { it.copy(startTimeMs = it.startTimeMs + index * lapMs) } }
}

/** Trailing silence is part of a lap, so it must exist as a gap that fall ramps and later laps can see. */
private fun List<HapticSegment>.coveringLastLap(pattern: HapticPattern): List<HapticSegment> {
  val end = pattern.durationMs + 2L * (pattern.durationMs - checkNotNull(pattern.loopStartMs))
  val covered = last().let { it.startTimeMs + it.durationMs }
  return if (covered < end) this + HapticSegment(covered, end - covered, 0f, 0.5f, isGap = true) else this
}

private fun List<HapticSegment>.splitAt(times: List<Long>): List<HapticSegment> = times.fold(this) { segments, time ->
  segments.flatMap { segment ->
    val offset = time - segment.startTimeMs
    // Events never cross a lap boundary, so only constant pulses, ramps, and gaps are cut here.
    if (offset <= 0L || offset >= segment.durationMs) {
      listOf(segment)
    } else {
      listOf(segment.copy(durationMs = offset), segment.copy(startTimeMs = time, durationMs = segment.durationMs - offset))
    }
  }
}

/**
 * Before API 29 the vibrator service measures the current ON run by following the loop until it is back
 * at the segment it started from. A run that starts before the loop never gets back there, so the service
 * spins while holding the lock that cancel() needs.
 */
private fun AndroidWaveform.neverTurnsOffAfterIntro(): Boolean = repeatIndex > 0 && amplitudes.drop(repeatIndex - 1).none { it == 0 }

private fun AndroidWaveform.withOffBeforeLoop(): AndroidWaveform {
  val last = repeatIndex - 1
  if (timings[last] == 1L) return copy(amplitudes = amplitudes.copyOf().also { it[last] = 0 })
  val newTimings = timings.toMutableList().also {
    it[last] -= 1L
    it.add(repeatIndex, 1L)
  }
  val newAmplitudes = amplitudes.toMutableList().also { it.add(repeatIndex, 0) }
  return AndroidWaveform(newTimings.toLongArray(), newAmplitudes.toIntArray(), repeatIndex + 1)
}

/** Cuts a waveform of three laps into the intro and one repeating lap. */
private fun AndroidWaveform.loopedAt(loopStartMs: Long, lapMs: Long): AndroidWaveform {
  val ends = timings.runningFold(0L) { end, timing -> end + timing }
  val (first, second, third) = List(3) { ends.indexOf(loopStartMs + it * lapMs) }
  fun lap(from: Int, to: Int) = timings.slice(from until to) to amplitudes.slice(from until to)
  // A pulse or ramp from the previous lap can make the first lap differ. It then plays once, before the loop.
  val repeatIndex = if (lap(first, second) == lap(second, third)) first else second
  val end = if (repeatIndex == first) second else third
  return AndroidWaveform(timings.copyOf(end), amplitudes.copyOf(end), repeatIndex)
}

private fun sampledWaveform(
  segments: List<HapticSegment>,
  amplitudeControl: Boolean,
  approximations: MutableList<HapticApproximation>,
  keptBoundaries: List<Long>,
): AndroidWaveform? {
  require(segments.size <= 200_000) { "Android waveform exceeds 200000 timeline segments" }
  val timings = mutableListOf<Long>()
  val amplitudes = mutableListOf<Int>()
  var sampleCount = 0
  var maxError = 0f
  var largestSampleMs = 0L
  for ((index, segment) in segments.withIndex()) {
    val varying = segment.intensity != segment.endIntensity
    val desiredCount = if (varying) (segment.durationMs - 1L) / 8L + 1L else 1L
    val count = minOf(desiredCount, (200_000 - sampleCount - (segments.size - index - 1)).toLong()).toInt()
    require(count > 0) { "Android waveform exceeds 200000 samples" }
    sampleCount += count
    for (sample in 0 until count) {
      val start = segment.durationMs / count * sample + (segment.durationMs % count * sample) / count
      val end = segment.durationMs / count * (sample + 1L) + (segment.durationMs % count * (sample + 1L)) / count
      val from = interpolate(segment.intensity, segment.endIntensity, start.toDouble() / segment.durationMs)
      val to = interpolate(segment.intensity, segment.endIntensity, end.toDouble() / segment.durationMs)
      val intensity = maxOf(from, to)
      val amplitude = when {
        intensity == 0f -> 0
        !amplitudeControl -> 255
        else -> (intensity * 255).toInt().coerceIn(1, 255)
      }
      // Android stores each waveform duration in an Int, even though createWaveform takes Longs.
      val keepBoundary = sample == 0 && segment.startTimeMs in keptBoundaries
      if (!keepBoundary && amplitudes.lastOrNull() == amplitude && timings.last() <= Int.MAX_VALUE.toLong() - (end - start)) {
        timings[timings.lastIndex] += end - start
      } else {
        timings += end - start
        amplitudes += amplitude
      }
      if (varying) {
        maxError = maxOf(maxError, abs(to - from))
        largestSampleMs = maxOf(largestSampleMs, end - start)
      }
    }
  }
  if (amplitudes.none { it > 0 }) return null
  if (largestSampleMs > 0L) approximations.report(HapticApproximationKind.CurveSampled, "Intensity curves use peak-preserving sample-and-hold; boundaries and zero intervals are retained (largest slice $largestSampleMs ms, intensity error <= $maxError plus 1/255 quantization).")
  return AndroidWaveform(timings.toLongArray(), amplitudes.toIntArray())
}

private fun interpolate(start: Float, end: Float, fraction: Double): Float = (start + (end.toDouble() - start) * fraction).toFloat()
