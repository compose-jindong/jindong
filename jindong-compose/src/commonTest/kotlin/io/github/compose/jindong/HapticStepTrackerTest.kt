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

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

private fun ticks(step: Float, vararg values: Float): List<Boolean> {
  val tracker = HapticStepTracker(step)
  return values.map(tracker::moveTo)
}

private fun tickCount(step: Float, values: Iterable<Float>): Int {
  val tracker = HapticStepTracker(step)
  return values.count(tracker::moveTo)
}

class HapticStepTrackerTest :
  FunSpec({
    test("the first value is silent wherever it lands") {
      listOf(0f, 0.05f, 0.1f, 7.3f, -4f).forEach { ticks(0.1f, it) shouldBe listOf(false) }
    }

    test("reaching a notch ticks and leaving it does not") {
      ticks(0.1f, 0f, 0.05f, 0.1f, 0.15f) shouldBe listOf(false, false, true, false)
      ticks(0.1f, 0f, 0.1f, 0f) shouldBe listOf(false, true, true)
      ticks(0.1f, 0f, 0.1f, 0.07f, 0.03f, 0f) shouldBe listOf(false, true, false, false, true)
    }

    test("passing a notch without resting on it ticks in both directions") {
      ticks(0.1f, 0.05f, 0.15f, 0.05f) shouldBe listOf(false, true, true)
    }

    test("a mirrored path ticks at the mirrored moments") {
      val path = floatArrayOf(0f, 3f, 10f, 14f, 21f, 20f, 9f, 0f, -4f, -10f, -25f)
      val mirrored = path.map { -it }.toFloatArray()
      ticks(10f, *mirrored) shouldBe ticks(10f, *path)
      ticks(10f, *path) shouldBe listOf(false, false, true, false, true, true, true, true, false, true, true)
    }

    test("staying inside a step is silent") {
      ticks(15f, 16f, 20f, 29f, 17f) shouldBe listOf(false, false, false, false)
    }

    test("jumping over several notches ticks once") {
      ticks(0.1f, 0f, 0.95f, 0.05f) shouldBe listOf(false, true, true)
    }

    test("accumulated floating-point steps tick once per notch and land on the last one") {
      val up = generateSequence(0f) { it + 0.1f }.take(11).toList()
      (up.last() == 1f) shouldBe false
      tickCount(0.1f, up) shouldBe 10
      ticks(0.1f, up.last(), 1f, 0.95f, 1f) shouldBe listOf(false, false, false, true)

      val down = generateSequence(1f) { it - 0.1f }.take(11).toList()
      tickCount(0.1f, down) shouldBe 10
    }

    test("noise around a notch ticks only on arrival") {
      listOf(0.1f to 0.3f, 0.1f to 100f, 0.1f to 100_000f, 15f to 360f).forEach { (step, notch) ->
        val below = Float.fromBits(notch.toBits() - 1)
        val above = Float.fromBits(notch.toBits() + 1)
        val noise = List(20) { listOf(below, above, notch) }.flatten()
        tickCount(step, listOf(notch - step / 2) + noise) shouldBe 1
        tickCount(step, noise) shouldBe 0
      }
    }

    test("noise at the edge of the notch tolerance does not tick repeatedly") {
      val edge = List(20) { listOf(1.0099f, 1.0101f) }.flatten()
      tickCount(1f, listOf(1.5f) + edge) shouldBe 1
    }

    test("non-finite values keep the position") {
      ticks(0.1f, Float.NaN, 0.05f, Float.POSITIVE_INFINITY, 0.06f, Float.NaN, 0.15f) shouldBe
        listOf(false, false, false, false, false, true)
    }

    test("extreme finite values do not fail") {
      ticks(Float.MIN_VALUE, -Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE) shouldBe listOf(false, true, false)
      ticks(Float.MAX_VALUE, 0f, 1f, -1f) shouldBe listOf(false, false, false)
    }

    test("a step that is not positive and finite is rejected") {
      listOf(0f, -0.1f, Float.NaN, Float.POSITIVE_INFINITY).forEach { step ->
        shouldThrow<IllegalArgumentException> { HapticStepTracker(step) }
      }
    }
  })
