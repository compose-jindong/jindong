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
package io.github.compose.jindong.core

import io.github.compose.jindong.core.dsl.buildHapticPattern
import io.github.compose.jindong.core.model.HapticPattern
import io.github.compose.jindong.core.model.repeated
import io.github.compose.jindong.core.model.reversed
import io.github.compose.jindong.core.model.scaleIntensity
import io.github.compose.jindong.core.model.then
import io.github.compose.jindong.core.model.timeStretch
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

internal val allPresets: Map<String, HapticPattern> = mapOf(
  "Success" to HapticPresets.Success,
  "Warning" to HapticPresets.Warning,
  "Error" to HapticPresets.Error,
  "Selection" to HapticPresets.Selection,
  "LightImpact" to HapticPresets.LightImpact,
  "HeavyImpact" to HapticPresets.HeavyImpact,
)

class HapticPresetsTest :
  FunSpec({
    allPresets.forEach { (name, preset) ->
      test("$name works with clip and every transform") {
        buildHapticPattern { clip(preset) } shouldBe preset
        (preset then preset).events.size shouldBe preset.events.size * 2
        preset.repeated(2) shouldBe (preset then preset)
        preset.reversed().durationMs shouldBe preset.durationMs
        preset.timeStretch(2f).durationMs shouldBe preset.durationMs * 2
        preset.scaleIntensity(0f).events.all { event ->
          event.intensityCurve?.points?.all { it.value == 0f } ?: (event.intensity.value == 0f)
        } shouldBe true
      }
    }
  })
