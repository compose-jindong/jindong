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
package io.github.compose.jindong.sample.sand

import androidx.compose.runtime.Immutable
import io.github.compose.jindong.core.model.HapticPattern
import io.github.compose.jindong.core.model.ScheduledHapticEvent
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

internal const val SAMPLES = 320

/** Thickness of the wave while the pattern pauses, as a part of its full thickness. */
private const val QUIET = 0.24f

/** A picture keeps its scale until the pattern outgrows it, so a small change makes a hill wider instead of moving all of them. */
private val spans = generateSequence(125f) { it * 1.2f }.takeWhile { it < 10_000f }.toList()

/** One vibration of the pattern: one hill, however long it is. */
@Immutable
class Hill(val startMs: Float, val endMs: Float, val event: ScheduledHapticEvent) {
  /** Strongest moment, from 0 to 1. */
  val strength: Float = event.intensityCurve?.points?.maxOf { it.value } ?: event.intensity.value

  fun strengthAt(ms: Float): Float = when {
    ms < startMs || ms >= endMs -> 0f
    else -> event.intensityCurve?.valueAt((ms - startMs).toLong()) ?: event.intensity.value
  }
}

/**
 * The wave of a pattern. The height of a hill is the strength of a vibration, its width is the length,
 * and the wave dips in the pauses.
 *
 * @param spanMs time from the left edge to the right edge
 */
@Immutable
class Dunes(pattern: HapticPattern, val spanMs: Float = spanFor(pattern)) {
  /** An impact has no length, but its hill has to be wide enough to see and to touch. */
  internal val shortestHillMs = spanMs * MIN_WIDTH

  val hills: List<Hill> = pattern.events.map { event ->
    val length = max(event.durationMs.toFloat(), shortestHillMs)
    Hill(event.startTimeMs.toFloat(), event.startTimeMs + length, event)
  }

  /** Height of the middle of the wave, 1 for the strongest hill and below 0 in a dip. */
  internal val center = FloatArray(SAMPLES)
  internal val thickness = FloatArray(SAMPLES)

  /** How strongly the device vibrates at each sample. */
  internal val force = FloatArray(SAMPLES)

  // Nothing is felt before the first vibration or after the last one, so a pause there is not part of the wave.
  private val endMs = hills.maxOfOrNull { it.endMs } ?: 0f
  private val startMs = hills.minOfOrNull { it.startMs } ?: 0f

  init {
    for (i in 0 until SAMPLES) {
      val ms = timeOf(i)
      if (ms in startMs..endMs) thickness[i] = QUIET
    }
    hills.forEachIndexed { index, hill ->
      raise(hill)
      if (index > 0) dip(hills[index - 1], hill)
    }
    // The sand runs out toward both ends.
    for (i in 0 until SAMPLES) {
      val ms = timeOf(i)
      val inside = min(ms - startMs, endMs - ms) / (spanMs * 0.04f)
      if (inside < 1f) thickness[i] *= max(0f, inside).pow(0.6f)
    }
    soften(center, 2)
    soften(thickness, 2)
  }

  fun timeAt(fraction: Float): Float = timeAt(fraction, spanMs)

  internal fun timeOf(sample: Int): Float = timeAt((sample + 0.5f) / SAMPLES)

  fun fractionAt(ms: Float): Float = ms / spanMs + LEAD

  /** The hill at [fraction] of the width, or the closest one. */
  fun hillAt(fraction: Float): Int {
    val ms = timeAt(fraction)
    return hills.indices.minByOrNull { max(0f, max(hills[it].startMs - ms, ms - hills[it].endMs)) } ?: -1
  }

  private fun raise(hill: Hill) {
    val width = hill.endMs - hill.startMs
    val slope = min(0.5f, spanMs * 0.085f / width)
    forEachSample(hill.startMs, hill.endMs) { i, part ->
      val curve = hill.event.intensityCurve
      // Only a long hill with one strength needs a round top. A curve has its own shape.
      val dome = if (curve == null) 0.78f + 0.22f * sin(PI.toFloat() * part) else 1f
      val level = curve?.valueAt((part * width).toLong()) ?: hill.strength
      val edge = if (curve == null) sin(min(min(part, 1f - part) / slope, 1f) * PI.toFloat() / 2f) else 1f
      center[i] = level * edge * dome
      force[i] = max(force[i], hill.strengthAt(hill.startMs + part * width))
      thickness[i] = QUIET + (1f - QUIET) * (0.35f + 0.65f * level) * edge * min(1f, level * 4f)
    }
  }

  private fun dip(before: Hill, after: Hill) {
    val gap = after.startMs - before.endMs
    if (gap <= 0f) return
    // A long pause lies almost flat, so that it reads as silence.
    val depth = 0.42f * min(before.strength, after.strength) * min(1f, spanMs * 0.14f / gap).pow(1.2f)
    forEachSample(before.endMs, after.startMs) { i, part ->
      val arc = (1f - cos(2f * PI.toFloat() * part)) / 2f
      center[i] = -depth * arc
      thickness[i] += 0.3f * depth * arc
    }
  }

  private inline fun forEachSample(fromMs: Float, toMs: Float, action: (index: Int, part: Float) -> Unit) {
    for (i in 0 until SAMPLES) {
      val ms = timeOf(i)
      if (ms >= fromMs && ms < toMs) action(i, (ms - fromMs) / (toMs - fromMs))
    }
  }

  companion object {
    /** The time at [fraction] of the width of a picture that shows [spanMs]. */
    fun timeAt(fraction: Float, spanMs: Float): Float = (fraction - LEAD) * spanMs

    private const val LEAD = 0.07f

    private const val MIN_WIDTH = 0.06f

    fun spanFor(pattern: HapticPattern): Float {
      // The pause at the end of a loop is part of what repeats.
      val length = (if (pattern.isEndless) pattern.durationMs else pattern.events.maxOfOrNull { it.startTimeMs + it.durationMs } ?: 0L).toFloat()
      return (spans.firstOrNull { it >= length } ?: length) / (1f - 2f * LEAD)
    }
  }
}

/** Rounds corners by averaging each value with its neighbors. */
internal fun soften(values: FloatArray, reach: Int, passes: Int = 3) {
  val source = FloatArray(values.size)
  repeat(passes) {
    values.copyInto(source)
    for (i in values.indices) {
      var sum = 0f
      for (j in i - reach..i + reach) sum += source[j.coerceIn(0, values.lastIndex)]
      values[i] = sum / (2 * reach + 1)
    }
  }
}
