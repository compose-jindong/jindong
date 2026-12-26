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

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runComposeUiTest
import io.github.compose.jindong.core.dsl.buildHapticPattern
import io.github.compose.jindong.core.executor.HapticExecutor
import io.github.compose.jindong.core.model.scaleIntensity
import io.github.compose.jindong.core.ms
import io.github.compose.jindong.executor.RecordingHapticExecutor
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class RememberHapticExecutorTest :
  FunSpec({
    test("plays on the executor of the provider with its settings") {
      runComposeUiTest {
        val pattern = buildHapticPattern { haptic(50.ms) }
        val provided = RecordingHapticExecutor()
        lateinit var remembered: HapticExecutor
        setContent {
          ProvideHapticExecutor(provided, intensityScale = 0.5f) { remembered = rememberHapticExecutor() }
        }
        waitForIdle()
        remembered.executeAsync(pattern)
        provided.asyncPlaybacks.single().pattern shouldBe pattern.scaleIntensity(0.5f)
      }
    }
  })
