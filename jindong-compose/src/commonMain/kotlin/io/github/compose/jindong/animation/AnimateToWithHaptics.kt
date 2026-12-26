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

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationEndReason
import androidx.compose.animation.core.AnimationResult
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.TargetBasedAnimation
import androidx.compose.animation.core.spring
import androidx.compose.ui.MotionDurationScale
import io.github.compose.jindong.core.executor.HapticExecutor
import io.github.compose.jindong.core.executor.HapticHandle
import io.github.compose.jindong.rememberHapticExecutor
import kotlinx.coroutines.currentCoroutineContext

/**
 * Runs [Animatable.animateTo] and plays [haptics] at the matching moments of the animation.
 *
 * ```kotlin
 * val executor = rememberHapticExecutor()
 * val knob = remember { Animatable(0f) }
 *
 * scope.launch {
 *   knob.animateToWithHaptics(90f, executor, spring(dampingRatio = 0.4f)) {
 *     onCrossing(90f) { transient() }
 *     onSettle { transient(HapticIntensity.LIGHT) }
 *   }
 * }
 * ```
 *
 * The trajectory is computed from the current value and [initialVelocity] before the animation
 * starts and played as one pattern, so the timing does not depend on the frame rate. See
 * [toHapticPattern] for the accuracy of the crossings.
 *
 * - **Interruption**: cancelling the coroutine, or calling `animateTo`, `animateDecay`, `snapTo` or
 *   `stop` on this `Animatable`, stops the haptics. Calling this function again computes new haptics
 *   from the current value and velocity.
 * - **End**: this function returns when the animation ends, like `animateTo`. A placed pattern that is
 *   longer than the rest of the animation, such as the one from `onSettle`, plays to its end.
 * - **Bounds**: an animation that ends at a bound of this `Animatable` does not settle. Only the
 *   crossings before the bound are placed.
 * - **Duration scale**: the system animation scale at the start is applied. If it is 0, the value
 *   jumps to the target and nothing plays.
 * - **Failure**: a playback that cannot start does not affect the animation.
 *
 * Playback is requested in the first animation frame. What remains is the start delay of the device,
 * including the 10 ms that Core Haptics playback is scheduled ahead on iOS. When a running animation
 * is retargeted, the new one counts from the previous frame, so its haptics start up to one more
 * frame late. Neither offset grows during the animation.
 *
 * @param targetValue Value to animate to
 * @param executor Executor that plays the haptics, see [rememberHapticExecutor]
 * @param animationSpec Finite animation of at most 60 seconds
 * @param initialVelocity Velocity to start with
 * @param haptics Haptics to place on the timeline
 * @throws IllegalArgumentException if [animationSpec] is infinite or too long. The current animation
 *   then continues.
 */
public suspend fun Animatable<Float, AnimationVector1D>.animateToWithHaptics(
  targetValue: Float,
  executor: HapticExecutor,
  animationSpec: AnimationSpec<Float> = spring(),
  initialVelocity: Float = velocity,
  haptics: AnimationHapticsScope.() -> Unit,
): AnimationResult<Float, AnimationVector1D> {
  val lowerBound = lowerBound
  val upperBound = upperBound
  val pattern = compileAnimationHaptics(
    animation = TargetBasedAnimation(animationSpec, typeConverter, value, targetValue, initialVelocity),
    durationScale = currentCoroutineContext()[MotionDurationScale]?.scaleFactor ?: 1f,
    lowerBound = lowerBound ?: Float.NEGATIVE_INFINITY,
    upperBound = upperBound ?: Float.POSITIVE_INFINITY,
    haptics = haptics,
  )

  var pending = pattern.events.isNotEmpty()
  var playback: HapticHandle? = null
  var ranAsComputed = false
  try {
    val result = animateTo(targetValue, animationSpec, initialVelocity) {
      if (pending) {
        pending = false
        // Missing feedback must not break the animation. HapticHandle.failure reports the cause.
        playback = runCatching { executor.executeAsync(pattern) }.getOrNull()
      }
    }
    // Bounds that changed on the way ended the animation earlier than the pattern assumes.
    ranAsComputed = result.endReason == AnimationEndReason.Finished ||
      (lowerBound == this.lowerBound && upperBound == this.upperBound)
    return result
  } finally {
    if (!ranAsComputed) runCatching { playback?.cancel() }
  }
}
