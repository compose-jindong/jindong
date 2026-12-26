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

import io.github.compose.jindong.core.dsl.HapticDslMarker
import io.github.compose.jindong.core.dsl.HapticPatternScope

/** Places haptics on the timeline of an animation. The block runs once, before the animation starts. */
@HapticDslMarker
public class AnimationHapticsScope internal constructor() {
  internal val crossings = mutableListOf<CrossingTracker>()
  internal val settles = mutableListOf<HapticPatternScope.() -> Unit>()

  /**
   * Places [haptic] each time the animated value passes from one side of [value] to the other, in
   * either direction. Call it several times to follow several values.
   *
   * Starting on [value], touching it and turning back, and ending on it are not crossings. Use
   * [onSettle] for the end. If the animation rests on [value] and then moves on to the other side,
   * the crossing is where it first reached [value].
   *
   * A bouncy spring keeps crossing its target while it slows down. To avoid a buzz, a crossing is
   * skipped when it is slower than [minRelativeSpeed] times the fastest earlier crossing of the
   * same [value]. The first crossing always plays. Pass 0 to place every crossing.
   *
   * @param value Animated value to watch
   * @param minRelativeSpeed Speed limit from 0 to 1 for repeated crossings
   * @param haptic Pattern to place. Its argument is the velocity at the crossing in units per second
   *   of unscaled animation time, positive when the value is increasing.
   */
  public fun onCrossing(
    value: Float,
    minRelativeSpeed: Float = 0.1f,
    haptic: HapticPatternScope.(velocity: Float) -> Unit,
  ) {
    require(value.isFinite()) { "value must be finite, was $value" }
    require(minRelativeSpeed in 0f..1f) { "minRelativeSpeed must be in 0..1, was $minRelativeSpeed" }
    crossings += CrossingTracker(value, minRelativeSpeed, haptic)
  }

  /** Places [haptic] at the end of the animation, when it reaches its target value. */
  public fun onSettle(haptic: HapticPatternScope.() -> Unit) {
    settles += haptic
  }
}
