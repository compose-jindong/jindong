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
package io.github.compose.jindong.sample.components

import androidx.compose.runtime.Immutable
import io.github.compose.jindong.core.model.HapticPattern
import io.github.compose.jindong.core.model.ScheduledHapticEvent

/** One vibration on a timeline, with every value as a fraction of the plot. */
@Immutable
data class TimelineBar(
  val leftFraction: Float,
  val widthFraction: Float,
  val heightFraction: Float,
  val endHeightFraction: Float = heightFraction,
)

/**
 * Converts the events of a [HapticPattern] into [TimelineBar]s.
 *
 * - Instantaneous impacts get a minimum width so that they stay visible.
 * - Zero intensity stays zero.
 * - An intensity curve produces one bar for each interval between control points.
 * - An endless pattern repeats its lap until the window is full.
 */
object TimelineMapper {
  fun toBars(pattern: HapticPattern, windowMs: Long): List<TimelineBar> {
    if (windowMs <= 0L) return emptyList()
    val window = windowMs.toFloat()
    return pattern.eventsWithin(windowMs).flatMap { event ->
      fun bar(start: Long, duration: Long, intensity: Float, endIntensity: Float = intensity) = TimelineBar(
        leftFraction = (start / window).coerceIn(0f, 1f),
        widthFraction = maxOf(MIN_WIDTH, duration / window),
        heightFraction = intensity * FULL_HEIGHT,
        endHeightFraction = endIntensity * FULL_HEIGHT,
      )
      event.intensityCurve?.points?.zipWithNext { left, right ->
        bar(event.startTimeMs + left.timeMs, right.timeMs - left.timeMs, left.value, right.value)
      } ?: listOf(bar(event.startTimeMs, event.durationMs, event.intensity.value))
    }
  }

  /** Reads the intensity back from a rendered bar. */
  fun intensityOf(bar: TimelineBar): Float = bar.heightFraction / FULL_HEIGHT
}

private const val MIN_WIDTH = 0.006f
internal const val FULL_HEIGHT = 0.98f

/** The height at [fraction] of the timeline, or 0 between vibrations. */
internal fun List<TimelineBar>.levelAt(fraction: Float): Float {
  val bar = firstOrNull { fraction >= it.leftFraction && fraction < it.leftFraction + it.widthFraction } ?: return 0f
  val inner = (fraction - bar.leftFraction) / bar.widthFraction
  return bar.heightFraction + (bar.endHeightFraction - bar.heightFraction) * inner
}

private fun HapticPattern.eventsWithin(windowMs: Long): List<ScheduledHapticEvent> {
  val loopStart = loopStartMs ?: return events
  val lapMs = durationMs - loopStart
  val lap = events.filter { it.startTimeMs >= loopStart }
  val laterLaps = (1..(windowMs - loopStart) / lapMs).flatMap { index ->
    lap.map { it.copy(startTimeMs = it.startTimeMs + index * lapMs) }
  }
  return events + laterLaps.filter { it.startTimeMs < windowMs }
}
