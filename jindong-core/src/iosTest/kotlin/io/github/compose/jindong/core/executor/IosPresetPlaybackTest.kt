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

import io.github.compose.jindong.core.allPresets
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class IosPresetPlaybackTest :
  FunSpec({
    val plans = allPresets.mapValues { it.value.iosPlaybackPlan(HapticDeviceCapabilities(true, true)) }

    allPresets.forEach { (name, preset) ->
      test("$name plays every event through Core Haptics at its requested time") {
        val plan = plans.getValue(name)
        plan.diagnostics.backend shouldBe HapticPlaybackBackend.IOS_CORE_HAPTICS
        plan.players.flatMap { it.events }.map { it.startTimeMs to it.durationMs } shouldBe
          preset.events.map { it.startTimeMs to it.durationMs }
      }
    }

    test("presets differ in timing alone") {
      plans.values.map { plan -> plan.players.flatMap { it.events }.map { it.startTimeMs to it.durationMs } }.toSet().size shouldBe plans.size
    }
  })
