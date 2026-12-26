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
import io.github.compose.jindong.core.model.HapticPattern

/**
 * Computes the haptics of this animation in advance, as one pattern that starts with the animation.
 *
 * ```kotlin
 * val pattern = TargetBasedAnimation(spring(0.4f), Float.VectorConverter, 0f, 90f, 0f)
 *   .toHapticPattern {
 *     onCrossing(90f) { transient() }
 *     onSettle { transient(HapticIntensity.LIGHT) }
 *   }
 * ```
 *
 * The animation is evaluated at every whole millisecond of its own time. A crossing is placed at the
 * first millisecond at which the value has reached or passed the watched value, so before scaling it
 * is never early and less than 1 ms late. A value that crosses and returns between two
 * neighbouring milliseconds is not seen.
 *
 * Placed patterns may overlap; they play like the branches of `parallel`. The result ends with the
 * last placed pattern, which can be before or after the end of the animation.
 *
 * To play the haptics of an `Animatable`, prefer [animateToWithHaptics], which also stops them.
 *
 * @param durationScale Factor by which the system stretches the animation, see
 *   [androidx.compose.ui.MotionDurationScale]. It moves the placements and does not stretch the
 *   placed patterns. 0 means that the animation is skipped and gives an empty pattern.
 * @param haptics Haptics to place on the timeline
 * @throws IllegalArgumentException if the animation is infinite or longer than 60 seconds before
 *   scaling. An undamped spring never ends and is rejected too.
 */
public fun TargetBasedAnimation<Float, AnimationVector1D>.toHapticPattern(
  durationScale: Float = 1f,
  haptics: AnimationHapticsScope.() -> Unit,
): HapticPattern = compileAnimationHaptics(this, durationScale, haptics = haptics)
