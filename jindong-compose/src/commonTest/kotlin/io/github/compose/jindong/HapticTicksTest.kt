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
@file:OptIn(ExperimentalTestApi::class)

package io.github.compose.jindong

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runComposeUiTest
import io.github.compose.jindong.core.executor.HapticExecutor
import io.github.compose.jindong.core.model.HapticEventType
import io.github.compose.jindong.core.model.HapticPattern
import io.github.compose.jindong.core.ms
import io.github.compose.jindong.dsl.Haptic
import io.github.compose.jindong.executor.LocalHapticExecutor
import io.github.compose.jindong.executor.RecordingHapticExecutor
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.awaitCancellation

class HapticTicksTest :
  FunSpec({
    test("a value plays one tick per crossing") {
      runComposeUiTest {
        val recorder = RecordingHapticExecutor()
        val value = mutableFloatStateOf(0.25f)
        setContent {
          CompositionLocalProvider(LocalHapticExecutor provides recorder) {
            HapticTicks(value = { value.floatValue }, step = 0.1f)
          }
        }

        waitForIdle()
        recorder.executedPatterns.size shouldBe 0

        value.floatValue = 0.28f
        waitForIdle()
        recorder.executedPatterns.size shouldBe 0

        value.floatValue = 0.3f
        waitForIdle()
        recorder.executedPatterns.size shouldBe 1
        recorder.executedPatterns.single().events.single().eventType shouldBe HapticEventType.TRANSIENT

        value.floatValue = 0.95f
        waitForIdle()
        recorder.executedPatterns.size shouldBe 2

        value.floatValue = 0.85f
        waitForIdle()
        recorder.executedPatterns.size shouldBe 3
      }
    }

    test("the value is not read during composition") {
      runComposeUiTest {
        val value = mutableFloatStateOf(0f)
        var reads = 0
        val read = {
          reads++
          value.floatValue
        }
        setContent {
          CompositionLocalProvider(LocalHapticExecutor provides RecordingHapticExecutor()) {
            HapticTicks(value = read, step = 1f)
          }
        }

        waitForIdle()
        reads = 0
        value.floatValue = 1f
        waitForIdle()
        // Only the flow reads it. A recomposition would add a second read.
        reads shouldBe 1
      }
    }

    test("changing the step restarts from the current value") {
      runComposeUiTest {
        val recorder = RecordingHapticExecutor()
        val value = mutableFloatStateOf(12f)
        val step = mutableFloatStateOf(10f)
        setContent {
          CompositionLocalProvider(LocalHapticExecutor provides recorder) {
            HapticTicks(value = { value.floatValue }, step = step.floatValue) { Haptic(10.ms) }
          }
        }

        waitForIdle()
        step.floatValue = 5f
        waitForIdle()
        recorder.executedPatterns.size shouldBe 0

        value.floatValue = 16f
        waitForIdle()
        recorder.executedPatterns.size shouldBe 1
      }
    }

    test("content changes are silent and the next tick uses the latest content") {
      runComposeUiTest {
        val recorder = RecordingHapticExecutor()
        val value = mutableFloatStateOf(0f)
        val duration = mutableIntStateOf(10)
        setContent {
          val durationMs = duration.intValue
          CompositionLocalProvider(LocalHapticExecutor provides recorder) {
            HapticTicks(value = { value.floatValue }, step = 1f) { Haptic(durationMs.ms) }
          }
        }

        waitForIdle()
        duration.intValue = 30
        waitForIdle()
        recorder.executedPatterns.size shouldBe 0

        value.floatValue = 1f
        waitForIdle()
        recorder.executedPatterns.single().events.single().durationMs shouldBe 30L
      }
    }

    test("content reads the value that caused the tick") {
      runComposeUiTest {
        val recorder = RecordingHapticExecutor()
        val value = mutableFloatStateOf(0f)
        setContent {
          CompositionLocalProvider(LocalHapticExecutor provides recorder) {
            HapticTicks(value = { value.floatValue }, step = 10f) { Haptic(value.floatValue.toInt().ms) }
          }
        }

        waitForIdle()
        value.floatValue = 10f
        waitForIdle()
        value.floatValue = 20f
        waitForIdle()
        recorder.executedPatterns.map { it.durationMs } shouldBe listOf(10L, 20L)
      }
    }

    test("a new tick replaces the one still playing, and moving inside a step does not") {
      runComposeUiTest {
        val executor = SuspendedExecutor()
        val value = mutableFloatStateOf(0f)
        setContent {
          CompositionLocalProvider(LocalHapticExecutor provides executor) {
            HapticTicks(value = { value.floatValue }, step = 1f)
          }
        }

        waitForIdle()
        value.floatValue = 1f
        waitForIdle()
        executor.log shouldBe listOf("start 1")

        value.floatValue = 1.5f
        waitForIdle()
        executor.log shouldBe listOf("start 1")

        value.floatValue = 2f
        waitForIdle()
        executor.log shouldBe listOf("start 1", "stop 1", "start 2")
      }
    }

    test("a playback failure does not stop later ticks") {
      runComposeUiTest {
        var attempts = 0
        val executor = object : HapticExecutor by RecordingHapticExecutor() {
          override suspend fun execute(pattern: HapticPattern) {
            attempts++
            error("Playback failed")
          }
        }
        val value = mutableFloatStateOf(0f)
        setContent {
          CompositionLocalProvider(LocalHapticExecutor provides executor) {
            HapticTicks(value = { value.floatValue }, step = 1f)
          }
        }

        waitForIdle()
        value.floatValue = 1f
        waitForIdle()
        value.floatValue = 2f
        waitForIdle()
        attempts shouldBe 2
      }
    }
  })

/** Never finishes a playback on its own, so only a replacement can stop it. */
private class SuspendedExecutor : HapticExecutor by RecordingHapticExecutor() {
  val log = mutableListOf<String>()
  private var started = 0

  override suspend fun execute(pattern: HapticPattern) {
    val id = ++started
    log += "start $id"
    try {
      awaitCancellation()
    } finally {
      log += "stop $id"
    }
  }
}
