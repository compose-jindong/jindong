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
@file:OptIn(InternalJindongApi::class, ExperimentalCoroutinesApi::class)

package io.github.compose.jindong.core.executor

import io.github.compose.jindong.core.ExperimentalJindongApi
import io.github.compose.jindong.core.InternalJindongApi
import io.github.compose.jindong.core.dsl.buildHapticPattern
import io.github.compose.jindong.core.dsl.hapticCurve
import io.github.compose.jindong.core.fake.MotorHapticExecutor
import io.github.compose.jindong.core.model.HapticIntensity
import io.github.compose.jindong.core.model.HapticPattern
import io.github.compose.jindong.core.ms
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.floats.plusOrMinus
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.testTimeSource
import kotlin.time.Duration.Companion.days
import kotlin.time.TestTimeSource

private val pulse = buildHapticPattern {
  haptic(60.ms, HapticIntensity.HIGH)
  delay(40.ms)
}
private val disabled = HapticSettings(isEnabled = false)

@OptIn(ExperimentalJindongApi::class)
class SettingsHapticExecutorTest :
  FunSpec({
    test("default settings pass the pattern through unchanged") {
      runTest {
        val motor = MotorHapticExecutor(testTimeSource)
        SettingsHapticExecutor(motor).execute(pulse)
        motor.played shouldBe listOf(pulse)
        testScheduler.currentTime shouldBe 100L
      }
    }

    test("disabled playback stays silent for the logical duration") {
      runTest {
        val motor = MotorHapticExecutor(testTimeSource)
        val executor = SettingsHapticExecutor(motor, disabled, testTimeSource)

        executor.execute(pulse)
        testScheduler.currentTime shouldBe 100L

        val handle = executor.executeAsync(pulse)
        advanceTimeBy(99)
        handle.isActive shouldBe true
        advanceTimeBy(1)
        handle.isActive shouldBe false
        motor.played.shouldBeEmpty()
      }
    }

    test("disabling stops the motor but a suspended execute keeps its timing") {
      runTest {
        val motor = MotorHapticExecutor(testTimeSource)
        val executor = SettingsHapticExecutor(motor, timeSource = testTimeSource)
        val job = launch { executor.execute(pulse) }
        advanceTimeBy(30)
        motor.isVibrating shouldBe true

        executor.settings = disabled
        runCurrent()
        motor.isVibrating shouldBe false
        job.isActive shouldBe true
        job.join()
        testScheduler.currentTime shouldBe 100L
      }
    }

    test("disabling stops the motor but a handle keeps its timing") {
      runTest {
        val motor = MotorHapticExecutor(testTimeSource)
        val executor = SettingsHapticExecutor(motor, timeSource = testTimeSource)
        val handle = executor.executeAsync(pulse)
        advanceTimeBy(30)

        executor.settings = disabled
        motor.isVibrating shouldBe false
        advanceTimeBy(69)
        handle.isActive shouldBe true
        advanceTimeBy(1)
        handle.isActive shouldBe false
      }
    }

    test("disabling does not revive a finished handle") {
      runTest {
        val motor = MotorHapticExecutor(testTimeSource)
        val executor = SettingsHapticExecutor(motor, timeSource = testTimeSource)
        val replaced = executor.executeAsync(pulse)
        val current = executor.executeAsync(pulse)
        executor.settings = disabled
        replaced.isActive shouldBe false
        current.isActive shouldBe true
        current.cancel()
        current.isActive shouldBe false
      }
    }

    test("enabling replays nothing and the next playback replaces a muted one") {
      runTest {
        val motor = MotorHapticExecutor(testTimeSource)
        val executor = SettingsHapticExecutor(motor, disabled, testTimeSource)
        val waiting = launch { executor.execute(pulse) }
        runCurrent()

        executor.settings = HapticSettings()
        runCurrent()
        motor.played.shouldBeEmpty()
        waiting.isActive shouldBe true

        val handle = executor.executeAsync(pulse)
        runCurrent()
        waiting.isCompleted shouldBe true
        handle.isActive shouldBe true
        motor.played shouldBe listOf(pulse)
      }
    }

    test("cancelling a disabled execute ends it at once") {
      runTest {
        val executor = SettingsHapticExecutor(MotorHapticExecutor(testTimeSource), disabled, testTimeSource)
        val job = launch { executor.execute(pulse) }
        advanceTimeBy(10)
        job.cancel()
        job.join()
        testScheduler.currentTime shouldBe 10L
      }
    }

    test("a scale change applies from the next playback, curves included") {
      runTest {
        val motor = MotorHapticExecutor(testTimeSource)
        val executor = SettingsHapticExecutor(motor, timeSource = testTimeSource)
        val curved = buildHapticPattern {
          continuous(
            100.ms,
            HapticIntensity.HIGH,
            intensityCurve = hapticCurve {
              point(0.ms, 0.2f)
              point(100.ms, 1f)
            },
          )
        }
        executor.executeAsync(curved)
        executor.settings = HapticSettings(intensityScale = 0.5f)
        motor.isVibrating shouldBe true
        motor.played shouldBe listOf(curved)

        executor.executeAsync(curved)
        val event = motor.played.last().events.single()
        event.intensity.value shouldBe (0.5f plusOrMinus 1e-6f)
        event.intensityCurve!!.points.map { it.value } shouldBe listOf(0.1f, 0.5f)
      }
    }

    test("diagnose reports silence while disabled and the scaled plan otherwise") {
      runTest {
        val motor = MotorHapticExecutor(testTimeSource)
        val executor = SettingsHapticExecutor(motor, disabled)
        executor.diagnose(pulse) shouldBe HapticPlaybackDiagnostics(
          backend = HapticPlaybackBackend.SILENT,
          capabilities = HapticDeviceCapabilities(supportsHaptics = true, supportsAmplitudeControl = false),
          logicalDurationMs = 100L,
          estimatedNativeDurationMs = 0L,
        )
        executor.settings = HapticSettings(intensityScale = 0f)
        executor.diagnose(pulse)
        motor.diagnosed.single().events.single().intensity.value shouldBe 0f
      }
    }

    test("a failure to stop while disabling is reported through the handle") {
      val failure = IllegalStateException("native stop failed")
      val executor = SettingsHapticExecutor(
        object : HapticExecutor by MotorHapticExecutor() {
          override fun executeAsync(pattern: HapticPattern) = object : HapticHandle {
            override val isActive = true
            override fun cancel() = throw failure
          }
        },
      )
      val handle = executor.executeAsync(pulse)
      executor.settings = disabled
      handle.failure shouldBe failure
    }

    test("a muted endless pattern stays active until it is stopped") {
      runTest {
        val endless = buildHapticPattern { repeatForever { include(pulse) } }
        val motor = MotorHapticExecutor(testTimeSource)
        val executor = SettingsHapticExecutor(motor, disabled, testTimeSource)

        val handle = executor.executeAsync(endless)
        val execution = launch { executor.execute(endless) }
        advanceTimeBy(1.days)
        execution.isCompleted shouldBe false
        handle.cancel()
        execution.cancelAndJoin()

        val second = executor.executeAsync(endless)
        advanceTimeBy(1.days)
        second.isActive shouldBe true
        second.cancel()
        second.isActive shouldBe false
        motor.played.shouldBeEmpty()
      }
    }

    test("a realtime player follows the settings") {
      val native = RecordingPlayer()
      val delegate = object : HapticExecutor by MotorHapticExecutor() {
        override fun createPlayer(): HapticPlayer = native
      }
      val executor = SettingsHapticExecutor(delegate, HapticSettings(intensityScale = 0.5f))
      val player = executor.createPlayer()
      player.start(0.8f)
      executor.settings = HapticSettings(intensityScale = 1f)
      player.update(2f, 0.3f)
      native.intensities shouldBe listOf(0.4f, 0.5f)

      executor.settings = disabled
      player.isActive shouldBe false
      player.start(0.8f)
      player.isActive shouldBe false
      executor.settings = HapticSettings()
      player.isActive shouldBe false
      player.start(0.8f)
      native.intensities shouldBe listOf(0.4f, 0.5f, 0.8f)
    }

    test("a realtime player replaces a muted pattern") {
      val delegate = object : HapticExecutor by MotorHapticExecutor() {
        override fun createPlayer(): HapticPlayer = RecordingPlayer()
      }
      val executor = SettingsHapticExecutor(delegate, disabled, TestTimeSource())
      val handle = executor.executeAsync(pulse)
      executor.settings = HapticSettings()
      handle.isActive shouldBe true
      executor.createPlayer().start(0.5f)
      handle.isActive shouldBe false
    }

    test("a usage change reaches the wrapped executor") {
      val delegate = object : UsageAwareExecutor, HapticExecutor by MotorHapticExecutor() {
        override var usage = HapticUsage.Touch
      }
      SettingsHapticExecutor(delegate).setUsage(HapticUsage.Alarm)
      delegate.usage shouldBe HapticUsage.Alarm
    }

    test("the scale must be a number in 0..1") {
      listOf(-0.01f, 1.01f, Float.NaN, Float.POSITIVE_INFINITY).forEach { scale ->
        shouldThrow<IllegalArgumentException> { HapticSettings(intensityScale = scale) }
      }
    }
  })

@OptIn(ExperimentalJindongApi::class)
private class RecordingPlayer : HapticPlayer {
  val intensities = mutableListOf<Float>()
  override var isActive = false
    private set

  override fun start(intensity: Float, sharpness: Float) {
    intensities += intensity
    isActive = true
  }

  override fun update(intensity: Float, sharpness: Float) {
    intensities += intensity
  }

  override fun stop() {
    isActive = false
  }
}
