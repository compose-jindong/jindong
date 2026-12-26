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

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.TargetBasedAnimation
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.repeatable
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import io.github.compose.jindong.core.model.HapticIntensity
import io.github.compose.jindong.core.model.HapticPattern
import io.github.compose.jindong.core.ms
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.assertions.withClue
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.collections.shouldStartWith
import io.kotest.matchers.shouldBe
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sqrt

class ToHapticPatternTest :
  FunSpec({
    test("crossings match the values of the animation for every kind of spec") {
      val specs = mapOf(
        "tween" to tween<Float>(durationMillis = 300, delayMillis = 40, easing = FastOutSlowInEasing),
        "keyframes" to risingFallingRising(),
        "repeatable" to repeatable(3, tween(120, easing = LinearEasing)),
        "spring" to spring(dampingRatio = 0.2f, stiffness = 400f),
      )
      specs.forEach { (name, spec) ->
        for (threshold in listOf(3.3f, 49f, 77.7f, 99.9f)) {
          withClue("$name at $threshold") {
            val times = crossingTimes(animation(spec), threshold)
            val oracle = animation(spec)
            val expected = (1L..oracle.durationNanos / 1_000_000L).filter { time ->
              val before = sign(oracle.getValueFromNanos((time - 1L) * 1_000_000L) - threshold)
              val after = sign(oracle.getValueFromNanos(time * 1_000_000L) - threshold)
              before != after
            }
            times shouldContainExactly expected
            (times.size % 2) shouldBe 1
          }
        }
      }
    }

    test("a tween crosses at the time given by its easing") {
      crossingTimes(animation(tween(200, easing = LinearEasing)), 30.1f) shouldContainExactly listOf(61L)
    }

    test("keyframes cross once per segment that passes the value") {
      crossingTimes(animation(risingFallingRising()), 49f) shouldContainExactly listOf(82L, 128L, 237L)
    }

    test("a spring crosses its target at the times of the damped oscillator") {
      val dampingRatio = 0.3
      val frequency = 20.0
      val spec = spring<Float>(dampingRatio.toFloat(), (frequency * frequency).toFloat())
      val times = crossingTimes(animation(spec), 100f)

      val dampedFrequency = frequency * sqrt(1.0 - dampingRatio * dampingRatio)
      val expected = List(times.size) { index ->
        ceil((PI - acos(dampingRatio) + index * PI) / dampedFrequency * 1_000.0).toLong()
      }
      times.shouldHaveSize(9)
      times shouldContainExactly expected
    }

    test("two crossings one millisecond apart are both found") {
      val spike = keyframes {
        durationMillis = 200
        49f at 100
        51f at 101
        49f at 102
        0f at 199
      }
      crossingTimes(animation(spike, target = 0f), 50.5f) shouldContainExactly listOf(101L, 102L)
    }

    test("a settling spring stops pulsing once its crossings are much slower than the fastest one") {
      val spec = spring<Float>(dampingRatio = 0.3f, stiffness = 400f)
      val all = crossingTimes(animation(spec), 100f, minRelativeSpeed = 0f)
      val default = animation(spec).toHapticPattern { onCrossing(100f) { transient() } }.startTimes()
      val first = crossingTimes(animation(spec), 100f, minRelativeSpeed = 1f)

      all shouldStartWith default
      default.shouldHaveSize(3)
      first shouldContainExactly all.take(1)
    }

    test("a slow single crossing still plays") {
      val pattern = animation(tween(1_000, easing = FastOutSlowInEasing)).toHapticPattern {
        onCrossing(50f) { transient() }
        onCrossing(99.99f) { transient() }
      }
      pattern.events.shouldHaveSize(2)
    }

    test("starting on the value is not a crossing but coming back through it is") {
      val pattern = animation(spring(dampingRatio = 0.3f, stiffness = 400f), initial = 100f, velocity = 500f)
        .toHapticPattern { onCrossing(100f) { transient() } }

      // Half a period of the damped oscillator.
      pattern.startTimes().first() shouldBe ceil(PI / (20.0 * sqrt(1.0 - 0.3 * 0.3)) * 1_000.0).toLong()
    }

    test("touching the value and ending on it are not crossings") {
      val touch = keyframes {
        durationMillis = 200
        50f at 100
      }
      crossingTimes(animation(touch, target = 0f), 50f).shouldBeEmpty()

      val pattern = animation(tween(200)).toHapticPattern {
        onCrossing(100f) { transient(HapticIntensity.STRONG) }
        onSettle { transient(HapticIntensity.LIGHT) }
      }
      pattern.events.map { it.startTimeMs to it.intensity } shouldContainExactly listOf(200L to HapticIntensity.LIGHT)
    }

    test("resting on the value before passing it counts once where it was reached") {
      val hold = keyframes {
        durationMillis = 300
        50f at 100
        50f at 200
      }
      crossingTimes(animation(hold), 50f) shouldContainExactly listOf(100L)
    }

    test("rounding errors while resting on the value are not crossings") {
      val holdAndReturn = keyframes {
        durationMillis = 300
        33.3f at 50
        33.3f at 250
      }
      crossingTimes(animation(holdAndReturn, target = 0f), 33.3f).shouldBeEmpty()
    }

    test("the velocity at a crossing is signed and in units per second") {
      val velocities = mutableListOf<Float>()
      animation(risingFallingRising()).toHapticPattern {
        onCrossing(49f) { velocity ->
          velocities += velocity
          transient()
        }
      }
      velocities.map { (it / 10f).roundToInt() * 10 } shouldContainExactly listOf(600, -400, 800)
    }

    test("a zero duration animation crosses and settles at its start") {
      val pattern = animation(snap()).toHapticPattern {
        onCrossing(50f) { transient(HapticIntensity.STRONG) }
        onSettle { transient(HapticIntensity.LIGHT) }
      }
      pattern.events.map { it.startTimeMs to it.intensity } shouldContainExactly
        listOf(0L to HapticIntensity.STRONG, 0L to HapticIntensity.LIGHT)
    }

    test("an animation that starts within its visibility threshold settles at once") {
      val pattern = animation(spring(dampingRatio = 0.5f), initial = 99.999f).toHapticPattern { onSettle { transient() } }
      pattern.startTimes() shouldContainExactly listOf(0L)
    }

    test("animations without a usable end are rejected") {
      val specs = listOf<AnimationSpec<Float>>(infiniteRepeatable(tween(100)), spring(dampingRatio = 0f), tween(60_001))
      specs.forEach { spec ->
        shouldThrow<IllegalArgumentException> { animation(spec).toHapticPattern { onSettle { transient() } } }
      }
      animation(tween(60_000)).toHapticPattern { onSettle { transient() } }.startTimes() shouldContainExactly listOf(60_000L)
    }

    test("the duration scale moves placements without stretching them") {
      val linear = animation(tween(200, easing = LinearEasing))
      val haptics: AnimationHapticsScope.() -> Unit = {
        onCrossing(30.1f) { continuous(10.ms) }
        onSettle { transient() }
      }
      val slow = linear.toHapticPattern(durationScale = 2f, haptics = haptics)
      slow.events.map { it.startTimeMs to it.durationMs } shouldContainExactly listOf(122L to 10L, 400L to 0L)
      linear.toHapticPattern(durationScale = 0f, haptics = haptics) shouldBe HapticPattern.Empty
      shouldThrow<IllegalArgumentException> { linear.toHapticPattern(durationScale = -1f, haptics = haptics) }
      shouldThrow<IllegalArgumentException> { linear.toHapticPattern(durationScale = Float.NaN, haptics = haptics) }
    }

    test("overlapping placements keep their own times and the longest one ends the pattern") {
      val pattern = animation(tween(100, easing = LinearEasing)).toHapticPattern {
        onCrossing(20.5f) { continuous(500.ms) }
        onCrossing(40.5f) { continuous(10.ms) }
      }
      pattern.events.map { it.startTimeMs to it.durationMs } shouldContainExactly listOf(21L to 500L, 41L to 10L)
      pattern.durationMs shouldBe 521L
    }

    test("an animation without placements gives an empty pattern") {
      animation(tween(100)).toHapticPattern { onCrossing(200f) { transient() } } shouldBe HapticPattern.Empty
    }
  })

private fun animation(
  spec: AnimationSpec<Float>,
  initial: Float = 0f,
  target: Float = 100f,
  velocity: Float = 0f,
): TargetBasedAnimation<Float, AnimationVector1D> = TargetBasedAnimation(spec, Float.VectorConverter, initial, target, velocity)

private fun risingFallingRising(): AnimationSpec<Float> = keyframes {
  durationMillis = 300
  60f at 100
  20f at 200
}

private fun crossingTimes(
  animation: TargetBasedAnimation<Float, AnimationVector1D>,
  threshold: Float,
  minRelativeSpeed: Float = 0f,
): List<Long> = animation.toHapticPattern { onCrossing(threshold, minRelativeSpeed) { transient() } }.startTimes()

private fun HapticPattern.startTimes(): List<Long> = events.map { it.startTimeMs }
