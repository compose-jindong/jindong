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
@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class, ExperimentalCoroutinesApi::class, ExperimentalJindongApi::class)

package io.github.compose.jindong.core.executor

import io.github.compose.jindong.core.ExperimentalJindongApi
import io.github.compose.jindong.core.dsl.buildHapticPattern
import io.github.compose.jindong.core.ms
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.testTimeSource
import platform.CoreHaptics.CHHapticDynamicParameterIDHapticIntensityControl
import platform.CoreHaptics.CHHapticDynamicParameterIDHapticSharpnessControl
import platform.CoreHaptics.CHHapticEventParameterIDHapticIntensity
import platform.CoreHaptics.CHHapticEventParameterIDHapticSharpness
import platform.CoreHaptics.CHHapticPatternKeyEvent
import platform.CoreHaptics.CHHapticPatternKeyEventDuration
import platform.CoreHaptics.CHHapticPatternKeyEventParameters
import platform.CoreHaptics.CHHapticPatternKeyParameter
import platform.CoreHaptics.CHHapticPatternKeyParameterID
import platform.CoreHaptics.CHHapticPatternKeyParameterValue
import platform.CoreHaptics.CHHapticPatternKeyPattern

class IosRealtimePlayerTest :
  FunSpec({
    test("updates change the running player after the start and skip unchanged values") {
      runTest {
        val fixture = iosFixture()
        val player = fixture.executor.createPlayer()
        player.start(0.2f)
        player.update(0.3f, 0.4f)
        player.update(0.6f, 0.7f)
        advanceTimeBy(IOS_SCHEDULING_LEAD_MS)
        runCurrent()
        fixture.engine.players.single().controls shouldBe emptyList()
        settle()
        fixture.engine.players.single().controls shouldBe listOf(IosHapticControls(0.6f, 0.7f))
        player.update(0.6f, 0.7f)
        settle()
        fixture.engine.players.single().controls.size shouldBe 1
        player.update(0f, 0.7f)
        settle()
        fixture.engine.players.single().controls.last() shouldBe IosHapticControls(0f, 0.7f)
        player.isActive shouldBe true
        player.stop()
        fixture.engine.players.single().stops shouldBe 1
        fixture.executor.release()
      }
    }

    test("the player and patterns replace each other") {
      runTest {
        val fixture = iosFixture()
        val player = fixture.executor.createPlayer()
        player.start(0.2f)
        val handle = fixture.executor.executeAsync(buildHapticPattern { haptic(1000.ms) })
        player.isActive shouldBe false
        fixture.engine.players.map { it.stops } shouldBe listOf(1, 0)
        player.stop()
        handle.isActive shouldBe true
        player.start(0.2f)
        handle.isActive shouldBe false
        handle.cancel()
        fixture.engine.players.map { it.stops } shouldBe listOf(1, 1, 0)
        player.isActive shouldBe true
        fixture.executor.release()
        fixture.engine.players.map { it.stops } shouldBe listOf(1, 1, 1)
      }
    }

    test("values sent while the engine starts apply when it is ready") {
      runTest {
        val fixture = iosFixture().apply { delaysEngineStart = true }
        val player = fixture.executor.createPlayer()
        player.start(0.2f)
        player.update(0.6f, 0.7f)
        settle()
        player.isActive shouldBe true
        fixture.engine.players shouldBe emptyList()

        fixture.engineStarts.single()()
        val native = fixture.engine.players.single()
        native.plan.initialControls shouldBe IosHapticControls(0.6f, 0.7f)
        player.update(0.9f, 0.7f)
        runCurrent()
        advanceTimeBy(IOS_SCHEDULING_LEAD_MS)
        runCurrent()
        native.controls shouldBe emptyList()
        settle()
        native.controls shouldBe listOf(IosHapticControls(0.9f, 0.7f))
        fixture.executor.release()
      }
    }

    test("a player stopped while the engine starts never vibrates") {
      runTest {
        val fixture = iosFixture().apply { delaysEngineStart = true }
        val player = fixture.executor.createPlayer()
        player.start(0.2f)
        player.stop()
        player.isActive shouldBe false
        fixture.engineStarts.single()()
        fixture.engine.players shouldBe emptyList()
        fixture.executor.release()
      }
    }

    test("a native start that fails after the engine started is reported") {
      runTest {
        val fixture = iosFixture().apply { delaysEngineStart = true }
        fixture.engine.failStartAt = 0
        val player = fixture.executor.createPlayer()
        player.start(0.2f)
        fixture.engineStarts.single()()
        player.isActive shouldBe false
        player.failure?.message shouldBe "player start failed"
        fixture.executor.release()
      }
    }

    test("a failed update stops the native player") {
      runTest {
        val fixture = iosFixture()
        val player = fixture.executor.createPlayer()
        player.start(0.2f)
        fixture.engine.failControls = true
        player.update(0.6f, 0.7f)
        settle()
        player.isActive shouldBe false
        player.failure?.message shouldBe "player update failed"
        fixture.engine.players.single().stops shouldBe 1
        fixture.executor.release()
      }
    }

    test("an engine reset ends the playback and the next start uses a new engine") {
      runTest {
        val fixture = iosFixture()
        val player = fixture.executor.createPlayer()
        player.start(0.2f)
        fixture.engine.onReset()
        fixture.drainCallbacks()
        player.isActive shouldBe false
        player.start(0.2f)
        player.isActive shouldBe true
        fixture.driver.engines.size shouldBe 2
        fixture.executor.release()
      }
    }

    test("the native pattern plays exactly the requested values in events of at most 30 seconds") {
      runTest {
        val plan = RealtimeTarget(0.25f, 0.75f, testTimeSource.markNow()).toIosPlayerPlan()
        val entries = plan.toCHHapticPattern().exportDictionaryAndReturnError(null)!![CHHapticPatternKeyPattern] as List<*>
        val events = entries.mapNotNull { (it as Map<*, *>)[CHHapticPatternKeyEvent] as? Map<*, *> }
        events.size shouldBe 20
        for (event in events) {
          (event[CHHapticPatternKeyEventDuration] as Number).toDouble() shouldBe 30.0
          val parameters = (event[CHHapticPatternKeyEventParameters] as List<*>).associate { it.idToValue() }
          parameters[CHHapticEventParameterIDHapticIntensity] shouldBe 1f
          parameters[CHHapticEventParameterIDHapticSharpness] shouldBe 0f
        }
        val controls = entries.mapNotNull { (it as Map<*, *>)[CHHapticPatternKeyParameter] }.associate { it.idToValue() }
        controls[CHHapticDynamicParameterIDHapticIntensityControl] shouldBe 0.25f
        controls[CHHapticDynamicParameterIDHapticSharpnessControl] shouldBe 0.75f
      }
    }
  })

private fun Any?.idToValue(): Pair<Any?, Float> {
  val parameter = this as Map<*, *>
  return parameter[CHHapticPatternKeyParameterID] to (parameter[CHHapticPatternKeyParameterValue] as Number).toFloat()
}

private fun TestScope.iosFixture() = IosFixture(testTimeSource, StandardTestDispatcher(testScheduler))

private fun TestScope.settle() {
  advanceTimeBy(20)
  runCurrent()
}
