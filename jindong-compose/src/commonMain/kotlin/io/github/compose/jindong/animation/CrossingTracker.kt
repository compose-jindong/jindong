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
package io.github.compose.jindong.animation

import io.github.compose.jindong.core.dsl.HapticPatternScope
import kotlin.math.abs
import kotlin.math.sign

private const val ROUNDING_TOLERANCE = 5e-7f

/** Finds the crossings of one [threshold] in values fed in time order. */
internal class CrossingTracker(
  private val threshold: Float,
  private val minRelativeSpeed: Float,
  val haptic: HapticPatternScope.(velocity: Float) -> Unit,
) {
  private var side = 0f
  private var fastest = 0f
  private var reached: Crossing? = null

  val accepted = mutableListOf<Crossing>()

  fun start(value: Float) {
    side = sideOf(value)
  }

  fun advance(timeMs: Long, value: Float, velocity: Float) {
    val newSide = sideOf(value)
    if (newSide == 0f) {
      if (side != 0f && reached == null) reached = Crossing(timeMs, velocity)
      return
    }
    if (side != 0f && newSide != side) accept(reached ?: Crossing(timeMs, velocity))
    side = newSide
    reached = null
  }

  private fun accept(crossing: Crossing) {
    val speed = abs(crossing.velocity)
    if (speed >= minRelativeSpeed * fastest) accepted += crossing
    fastest = maxOf(fastest, speed)
  }

  // Interpolating between two equal keyframes is off by a rounding error, which must not look like movement.
  private fun sideOf(value: Float): Float {
    val distance = value - threshold
    return if (abs(distance) <= ROUNDING_TOLERANCE * maxOf(abs(value), abs(threshold))) 0f else sign(distance)
  }

  class Crossing(val timeMs: Long, val velocity: Float)
}
