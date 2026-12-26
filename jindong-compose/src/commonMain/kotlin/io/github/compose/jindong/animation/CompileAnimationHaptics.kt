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

import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.TargetBasedAnimation
import io.github.compose.jindong.core.dsl.buildHapticPattern
import io.github.compose.jindong.core.model.HapticPattern
import io.github.compose.jindong.core.ms
import kotlin.math.roundToLong

private const val NANOS_PER_MS = 1_000_000L
private const val MAX_ANIMATION_MS = 60_000L

/**
 * Samples [animation] once per millisecond, the resolution of a pattern, and places [haptics].
 * Reaching [lowerBound] or [upperBound] ends the timeline there without settling, as `Animatable` does.
 */
internal fun compileAnimationHaptics(
  animation: TargetBasedAnimation<Float, AnimationVector1D>,
  durationScale: Float,
  lowerBound: Float = Float.NEGATIVE_INFINITY,
  upperBound: Float = Float.POSITIVE_INFINITY,
  haptics: AnimationHapticsScope.() -> Unit,
): HapticPattern {
  require(durationScale.isFinite() && durationScale >= 0f) {
    "durationScale must be finite and non-negative, was $durationScale"
  }
  require(!animation.isInfinite) { "An infinite animation cannot be turned into a haptic pattern" }
  // An animation that starts closer to its target than its visibility threshold can report a negative duration.
  val durationNanos = animation.durationNanos.coerceAtLeast(0L)
  require(durationNanos <= MAX_ANIMATION_MS * NANOS_PER_MS) {
    "The animation must not be longer than $MAX_ANIMATION_MS ms, was ${durationNanos / NANOS_PER_MS} ms"
  }
  if (durationScale == 0f) return HapticPattern.Empty

  val scope = AnimationHapticsScope().apply(haptics)
  val durationMs = (durationNanos + NANOS_PER_MS - 1L) / NANOS_PER_MS
  var previous = animation.initialValue
  var settled = true
  scope.crossings.forEach { it.start(previous) }
  for (timeMs in 0L..durationMs) {
    val unbounded = animation.getValueFromNanos(timeMs * NANOS_PER_MS)
    val value = unbounded.coerceIn(lowerBound, upperBound)
    val velocity = (value - previous) * 1_000f
    scope.crossings.forEach { it.advance(timeMs, value, velocity) }
    if (value != unbounded) {
      settled = false
      break
    }
    previous = value
  }

  val placements = buildList {
    scope.crossings.forEach { tracker ->
      tracker.accepted.forEach { crossing ->
        add(crossing.timeMs to buildHapticPattern { tracker.haptic(this, crossing.velocity) })
      }
    }
    if (settled) scope.settles.forEach { add(durationMs to buildHapticPattern(it)) }
  }
  return buildHapticPattern {
    parallel {
      placements.forEach { (timeMs, pattern) ->
        sequence {
          delay((timeMs * durationScale.toDouble()).roundToLong().ms)
          include(pattern)
        }
      }
    }
  }
}
