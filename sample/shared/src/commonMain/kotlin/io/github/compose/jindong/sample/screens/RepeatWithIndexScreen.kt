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
package io.github.compose.jindong.sample.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import io.github.compose.jindong.Jindong
import io.github.compose.jindong.core.model.HapticIntensity
import io.github.compose.jindong.core.ms
import io.github.compose.jindong.dsl.Delay
import io.github.compose.jindong.dsl.Haptic
import io.github.compose.jindong.dsl.RepeatWithIndex
import io.github.compose.jindong.sample.components.ActionButton
import io.github.compose.jindong.sample.components.Choice
import io.github.compose.jindong.sample.components.ModuleFrame
import io.github.compose.jindong.sample.components.Section
import io.github.compose.jindong.sample.components.Trace
import io.github.compose.jindong.sample.components.ValueSlider
import io.github.compose.jindong.sample.components.rememberPlayhead
import io.github.compose.jindong.sample.theme.JindongTheme

/** Every pass gets its own strength from its index. */
@Composable
fun RepeatWithIndexScreen(onBack: () -> Unit) {
  var count by remember { mutableIntStateOf(5) }
  var direction by remember { mutableStateOf(RampDirection.Out) }
  var playTrigger by remember { mutableIntStateOf(0) }
  val playhead = rememberPlayhead()
  val pattern = remember(count, direction) { repeatIndexPattern(count, direction) }

  ModuleFrame(
    title = "Repeat with index",
    lead = "The dark line on each block is the strength that the index asks for. The top of the block must touch it.",
    onBack = onBack,
    stage = {
      Trace(
        pattern,
        windowMs = 1120L,
        playhead = playhead,
        expected = List(count) { ramp(it, count, direction) },
      )
    },
    actions = {
      ActionButton(
        "Play",
        onClick = {
          playTrigger++
          playhead.play(pattern)
        },
        modifier = Modifier.weight(1f),
      )
    },
  ) {
    Section("Strength over the passes") {
      Choice(RampDirection.entries, direction, { direction = it }) { it.label }
    }
    ValueSlider(
      label = "Count",
      valueText = count.toString(),
      value = count.toFloat(),
      onValueChange = { count = it.toInt() },
      valueRange = 2f..8f,
      steps = 5,
    )
  }

  Jindong(playTrigger) {
    RepeatWithIndex(count) { index ->
      Haptic(70.ms, HapticIntensity.Custom(ramp(index, count, direction)))
      Delay(70.ms)
    }
  }
}
