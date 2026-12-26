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
package io.github.compose.jindong.core.executor

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TestTimeSource

class AndroidRealtimeOutputTest :
  FunSpec({
    test("unchanged and barely changed amplitudes do not replace the effect") {
      val fixture = MotorFixture(0.8f)
      fixture.motor.calls shouldBe listOf(204)
      fixture.update(0.8f) shouldBe false
      fixture.update(0.801f) shouldBe false
      fixture.update(0.82f) shouldBe false
      fixture.update(0.78f) shouldBe false
      fixture.update(0.85f) shouldBe true
      fixture.motor.calls shouldBe listOf(204, 216)
    }

    test("a slow drag is compared with the playing amplitude and cannot drift away") {
      val fixture = MotorFixture(0.5f)
      for (step in 1..50) fixture.update(0.5f + step / 100f)
      val played = fixture.motor.calls.last()
      (played >= 242) shouldBe true
      fixture.motor.calls.zipWithNext().all { (from, to) -> (to - from) * 20 >= from } shouldBe true
    }

    test("small steps of a weak vibration are still applied") {
      val fixture = MotorFixture(0.04f)
      fixture.update(0.045f) shouldBe true
      fixture.motor.calls shouldBe listOf(10, 11)
    }

    test("zero intensity is silent and a later positive intensity vibrates again") {
      val fixture = MotorFixture(0f)
      fixture.motor.calls shouldBe emptyList()
      fixture.output.refreshIn shouldBe Duration.INFINITE
      fixture.update(0.001f) shouldBe true
      fixture.update(0f) shouldBe true
      fixture.output.refreshIn shouldBe Duration.INFINITE
      fixture.update(0f) shouldBe false
      fixture.motor.calls shouldBe listOf(1, 0)
    }

    test("without amplitude control only on and off replace the effect") {
      val fixture = MotorFixture(0.2f, hasAmplitudeControl = false)
      fixture.update(0.9f) shouldBe false
      fixture.update(0f) shouldBe true
      fixture.update(0.1f) shouldBe true
      fixture.motor.calls shouldBe listOf(255, 0, 255)
    }

    test("an effect that is about to run out is replaced at the same amplitude") {
      val fixture = MotorFixture(0.8f)
      fixture.clock += 14_899.milliseconds
      fixture.update(0.8f) shouldBe false
      fixture.clock += 1.milliseconds
      fixture.output.refreshIn shouldBe Duration.ZERO
      fixture.update(0.8f) shouldBe true
      fixture.motor.calls shouldBe listOf(204, 204)
      fixture.output.refreshIn shouldBe 14_900.milliseconds
    }
  })

private class MotorFixture(initial: Float, hasAmplitudeControl: Boolean = true) {
  val clock = TestTimeSource()
  val motor = FakeMotor()
  val output = AndroidRealtimeOutput(target(initial), hasAmplitudeControl, clock, motor)
  fun update(intensity: Float): Boolean = output.update(target(intensity))
  private fun target(intensity: Float) = RealtimeTarget(intensity, 0.5f, clock.markNow())
}

/** Records amplitudes; `0` is a [silence] call. */
private class FakeMotor : AndroidRealtimeMotor {
  val calls = mutableListOf<Int>()
  override fun vibrate(amplitude: Int, durationMs: Long) {
    calls += amplitude
  }
  override fun silence() {
    calls += 0
  }
}
