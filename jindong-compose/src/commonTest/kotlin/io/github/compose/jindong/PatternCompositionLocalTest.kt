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

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runComposeUiTest
import io.github.compose.jindong.core.ms
import io.github.compose.jindong.dsl.Haptic
import io.github.compose.jindong.executor.LocalHapticExecutor
import io.github.compose.jindong.executor.RecordingHapticExecutor
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

private val LocalPulseMs = staticCompositionLocalOf { 1 }
private val LocalDynamicPulseMs = compositionLocalOf { 1 }

@OptIn(ExperimentalTestApi::class)
class PatternCompositionLocalTest :
  FunSpec({
    test("Jindong content reads the CompositionLocals around it") {
      runComposeUiTest {
        val recorder = RecordingHapticExecutor()
        setContent {
          CompositionLocalProvider(LocalHapticExecutor provides recorder, LocalPulseMs provides 40) {
            Jindong(Unit, playOnInitialComposition = true) { Haptic(LocalPulseMs.current.ms) }
          }
        }

        waitForIdle()
        recorder.playedMs() shouldBe listOf(40L)
      }
    }

    test("a changed CompositionLocal does not play and applies from the next key change") {
      runComposeUiTest {
        val recorder = RecordingHapticExecutor()
        val key = mutableIntStateOf(0)
        val pulseMs = mutableIntStateOf(40)
        setContent {
          CompositionLocalProvider(LocalHapticExecutor provides recorder, LocalPulseMs provides pulseMs.intValue) {
            Jindong(key.intValue, playOnInitialComposition = true) { Haptic(LocalPulseMs.current.ms) }
          }
        }

        waitForIdle()
        pulseMs.intValue = 70
        waitForIdle()
        recorder.playedMs() shouldBe listOf(40L)

        key.intValue++
        waitForIdle()
        recorder.playedMs() shouldBe listOf(40L, 70L)
      }
    }

    test("a changed dynamic CompositionLocal does not play and applies from the next key change") {
      runComposeUiTest {
        val recorder = RecordingHapticExecutor()
        val key = mutableIntStateOf(0)
        val pulseMs = mutableIntStateOf(40)
        setContent {
          CompositionLocalProvider(LocalHapticExecutor provides recorder, LocalDynamicPulseMs provides pulseMs.intValue) {
            Jindong(key.intValue, playOnInitialComposition = true) { Haptic(LocalDynamicPulseMs.current.ms) }
          }
        }

        waitForIdle()
        pulseMs.intValue = 70
        waitForIdle()
        recorder.playedMs() shouldBe listOf(40L)

        key.intValue++
        waitForIdle()
        recorder.playedMs() shouldBe listOf(40L, 70L)
      }
    }

    test("HapticTicks content reads the CompositionLocals of the moment it ticks") {
      runComposeUiTest {
        val recorder = RecordingHapticExecutor()
        val value = mutableFloatStateOf(0f)
        val pulseMs = mutableIntStateOf(40)
        setContent {
          CompositionLocalProvider(LocalHapticExecutor provides recorder, LocalPulseMs provides pulseMs.intValue) {
            HapticTicks(value = { value.floatValue }, step = 1f) { Haptic(LocalPulseMs.current.ms) }
          }
        }

        waitForIdle()
        value.floatValue = 1f
        waitForIdle()
        pulseMs.intValue = 70
        waitForIdle()
        recorder.playedMs() shouldBe listOf(40L)

        value.floatValue = 2f
        waitForIdle()
        recorder.playedMs() shouldBe listOf(40L, 70L)
      }
    }
  })

private fun RecordingHapticExecutor.playedMs(): List<Long> = executedPatterns.map { it.durationMs }
