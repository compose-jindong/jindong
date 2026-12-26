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
package io.github.compose.jindong

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.round

private const val BOUNDARY_TOLERANCE = 0.01
private const val MAX_BOUNDARY_TOLERANCE = 0.25

// Two Float ulps. Rounding error grows with the distance from zero, so the tolerance has to as well.
private const val RELATIVE_TOLERANCE = 2.4e-7

/**
 * Decides when a moving value ticks. Notches sit at whole multiples of [step], including zero.
 *
 * A move ticks when it reaches or passes a notch other than the one it started on. Leaving a notch
 * is silent, which makes both directions behave the same: 0.0 to 0.1 and back to 0.0 with a step
 * of 0.1 ticks once on each arrival.
 */
internal class HapticStepTracker(private val step: Float) {
  init {
    require(step > 0f && step.isFinite()) { "step must be positive and finite, was $step" }
  }

  // In steps: a whole number while on a notch, and halfway between two notches otherwise.
  private var position: Double? = null

  /** Moves to [value] and returns whether that ticks. The first finite value never does. */
  fun moveTo(value: Float): Boolean {
    if (!value.isFinite()) return false
    val previous = position
    val current = locate(value.toDouble() / step, previous)
    position = current
    return when {
      previous == null -> false
      current > previous -> floor(current) > previous
      else -> ceil(current) < previous
    }
  }

  private fun locate(steps: Double, previous: Double?): Double {
    val notch = round(steps)
    val tolerance = minOf(BOUNDARY_TOLERANCE + abs(steps) * RELATIVE_TOLERANCE, MAX_BOUNDARY_TOLERANCE)
    // Leaving takes twice the distance of arriving, so noise at the tolerance edge cannot tick again.
    val reach = if (notch == previous) tolerance * 2 else tolerance
    return if (abs(steps - notch) <= reach) notch else floor(steps) + 0.5
  }
}
