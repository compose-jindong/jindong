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
@file:OptIn(ExperimentalTestApi::class, InternalJindongApi::class)

package io.github.compose.jindong

import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runComposeUiTest
import io.github.compose.jindong.core.InternalJindongApi
import io.github.compose.jindong.core.dsl.buildHapticPattern
import io.github.compose.jindong.core.executor.HapticExecutor
import io.github.compose.jindong.core.executor.HapticHandle
import io.github.compose.jindong.core.executor.HapticPlaybackBackend
import io.github.compose.jindong.core.executor.HapticPlaybackDiagnostics
import io.github.compose.jindong.core.executor.HapticSettings
import io.github.compose.jindong.core.model.HapticIntensity
import io.github.compose.jindong.core.model.HapticPattern
import io.github.compose.jindong.core.ms
import io.github.compose.jindong.dsl.Haptic
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.awaitCancellation

class JindongProviderSettingsTest :
  FunSpec({
    test("changing settings neither recomposes the content, replays, nor releases the executor") {
      runComposeUiTest {
        val executor = HangingExecutor()
        val settings = mutableStateOf(HapticSettings())
        val trigger = mutableStateOf(0)
        var compositions = 0
        // Created once, so only the provider itself could make the content recompose.
        val content: @Composable () -> Unit = {
          compositions++
          Jindong(trigger.value) { Haptic(1000.ms, HapticIntensity.HIGH) }
        }
        setContent {
          ProvideHapticExecutor(executor, settings.value.isEnabled, settings.value.intensityScale, content)
        }
        waitForIdle()
        trigger.value = 1
        waitForIdle()
        executor.played.size shouldBe 1
        val before = compositions

        settings.value = HapticSettings(intensityScale = 0.5f)
        waitForIdle()
        executor.cancellations shouldBe 0
        settings.value = HapticSettings(isEnabled = false)
        waitForIdle()
        executor.cancellations shouldBe 1
        settings.value = HapticSettings()
        waitForIdle()

        compositions shouldBe before
        executor.played.size shouldBe 1
        executor.releases shouldBe 0
      }
    }

    test("a key that changes together with a setting plays with the new setting") {
      runComposeUiTest {
        val executor = HangingExecutor()
        val settings = mutableStateOf(HapticSettings())
        val trigger = mutableStateOf(0)
        setContent {
          ProvideHapticExecutor(executor, settings.value.isEnabled, settings.value.intensityScale) {
            Jindong(trigger.value) { Haptic(1000.ms, HapticIntensity.HIGH) }
          }
        }
        waitForIdle()
        settings.value = HapticSettings(isEnabled = false)
        trigger.value = 1
        waitForIdle()
        executor.played.size shouldBe 0

        settings.value = HapticSettings(intensityScale = 0.5f)
        trigger.value = 2
        waitForIdle()
        executor.played.single().events.single().intensity.value shouldBe 0.5f
      }
    }

    test("diagnostics follow the settings") {
      runComposeUiTest {
        val settings = mutableStateOf(HapticSettings())
        var diagnostics: HapticPlaybackDiagnostics? = null
        val pattern = buildHapticPattern { haptic(100.ms) }
        val diagnosed = HangingExecutor()
        setContent {
          ProvideHapticExecutor(diagnosed, settings.value.isEnabled, settings.value.intensityScale) {
            diagnostics = rememberHapticPlaybackDiagnostics(pattern)
          }
        }
        waitForIdle()
        diagnostics?.backend shouldBe HapticPlaybackBackend.CUSTOM
        settings.value = HapticSettings(isEnabled = false)
        waitForIdle()
        diagnostics?.backend shouldBe HapticPlaybackBackend.SILENT
      }
    }

    test("the public provider rejects an invalid scale") {
      shouldThrow<IllegalArgumentException> {
        compilePattern { JindongProvider(intensityScale = Float.NaN) { } }
      }
    }
  })

private class HangingExecutor : HapticExecutor {
  val played = mutableListOf<HapticPattern>()
  var cancellations = 0
  var releases = 0
  override val isSupported = true
  override suspend fun execute(pattern: HapticPattern) {
    played += pattern
    try {
      awaitCancellation()
    } finally {
      cancellations++
    }
  }
  override fun executeAsync(pattern: HapticPattern): HapticHandle = error("unused")
  override fun release() {
    releases++
  }
}
