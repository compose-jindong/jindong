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

import kotlin.math.min

/**
 * Knows how long ago the pattern passed each part of the wave. The rest of the motion follows from
 * that: the wave shakes and throws up its sand where the pattern has just been.
 */
internal class SandMotion {
  /** Seconds since the pattern passed a sample, or [AT_REST]. */
  val ago = FloatArray(SAMPLES) { AT_REST }

  /** How strong the vibration was there, and how high the wave lay. A wave can move on while its sand still falls. */
  val force = FloatArray(SAMPLES)
  val launch = FloatArray(SAMPLES)
  val isMoving: Boolean get() = ago.any { it < SETTLE_SECONDS }

  /** How far the pattern has come. */
  private var lastMs = BEFORE
  private var tailMs = 0f

  /** Moves on by [seconds]. The pattern is at [positionMs]. Returns false when the sand is at rest. */
  fun advance(dunes: Dunes, positionMs: Float, isPlaying: Boolean, seconds: Float): Boolean {
    val stepMs = seconds * 1000f
    for (i in 0 until SAMPLES) ago[i] += seconds
    val fromMs: Float
    val toMs: Float
    if (!isPlaying && positionMs <= lastMs) {
      // An impact is over at once, but its hill is wide enough to see. The motion finishes that hill.
      fromMs = lastMs
      val rest = min(stepMs, tailMs)
      toMs = lastMs + rest
      // Not the distance between the positions: rounding could leave a rest that never reaches 0.
      tailMs -= rest
    } else {
      // The position is smaller than before when the pattern starts again.
      fromMs = if (positionMs > lastMs) lastMs else positionMs - stepMs
      toMs = positionMs
      tailMs = dunes.shortestHillMs
    }
    lastMs = toMs
    for (i in 0 until SAMPLES) {
      val ms = dunes.timeOf(i)
      if (ms > fromMs && ms <= toMs) pass(dunes, i, (toMs - ms) / 1000f)
    }
    return isPlaying || tailMs > 0f || isMoving
  }

  /** Lets one [hill] vibrate at once, without a pattern that passes. */
  fun strike(dunes: Dunes, hill: Hill) {
    for (i in 0 until SAMPLES) if (dunes.timeOf(i) in hill.startMs..hill.endMs) pass(dunes, i, 0f)
  }

  /** Moves on by [seconds] after a [strike]. Returns false when the sand is at rest. */
  fun settle(seconds: Float): Boolean {
    for (i in 0 until SAMPLES) ago[i] += seconds
    return isMoving
  }

  private fun pass(dunes: Dunes, sample: Int, seconds: Float) {
    ago[sample] = seconds
    force[sample] = dunes.force[sample]
    launch[sample] = dunes.center[sample]
  }

  fun rest() {
    ago.fill(AT_REST)
    lastMs = BEFORE
    tailMs = 0f
  }

  internal companion object {
    const val AT_REST = Float.POSITIVE_INFINITY

    /** The last grain is back on the wave by then. */
    const val SETTLE_SECONDS = 0.9f
    private const val BEFORE = -1f
  }
}
