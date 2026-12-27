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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runComposeUiTest
import io.github.compose.jindong.core.executor.HapticCapabilities
import io.github.compose.jindong.core.executor.HapticExecutor
import io.github.compose.jindong.executor.LocalHapticExecutor
import io.github.compose.jindong.executor.RecordingHapticExecutor
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

@OptIn(ExperimentalTestApi::class)
class HapticCapabilitiesTest :
  FunSpec({
    test("capabilities follow the provided executor") {
      runComposeUiTest {
        val executor = mutableStateOf(fakeExecutor(hasAmplitudeControl = true))
        var capabilities: HapticCapabilities? = null
        setContent {
          CompositionLocalProvider(LocalHapticExecutor provides executor.value) {
            capabilities = rememberHapticCapabilities()
          }
        }

        waitForIdle()
        capabilities shouldBe HapticCapabilities(isSupported = true, hasAmplitudeControl = true)

        executor.value = fakeExecutor(hasAmplitudeControl = false)
        waitForIdle()
        capabilities shouldBe HapticCapabilities(isSupported = true, hasAmplitudeControl = false)
      }
    }
  })

private fun fakeExecutor(hasAmplitudeControl: Boolean): HapticExecutor = object : HapticExecutor by RecordingHapticExecutor() {
  override val hasAmplitudeControl = hasAmplitudeControl
}
