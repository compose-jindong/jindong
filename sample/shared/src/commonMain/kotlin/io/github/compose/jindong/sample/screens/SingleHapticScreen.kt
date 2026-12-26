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

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.compose.jindong.Jindong
import io.github.compose.jindong.JindongProvider
import io.github.compose.jindong.core.executor.HapticUsage
import io.github.compose.jindong.core.model.HapticIntensity
import io.github.compose.jindong.core.ms
import io.github.compose.jindong.dsl.Haptic
import io.github.compose.jindong.sample.components.ActionButton
import io.github.compose.jindong.sample.components.Choice
import io.github.compose.jindong.sample.components.ModuleFrame
import io.github.compose.jindong.sample.components.Section
import io.github.compose.jindong.sample.components.Trace
import io.github.compose.jindong.sample.components.ValueSlider
import io.github.compose.jindong.sample.components.formatFixed
import io.github.compose.jindong.sample.components.rememberPlayhead
import io.github.compose.jindong.sample.theme.JindongTheme

/** One vibration. The width of the block is its length, and the height is its strength. */
@Composable
fun SingleHapticScreen(onBack: () -> Unit) {
  var duration by remember { mutableIntStateOf(120) }
  var strength by remember { mutableStateOf(Strength.Medium) }
  var customIntensity by remember { mutableFloatStateOf(0.5f) }
  var usage by remember { mutableStateOf(HapticUsage.Touch) }
  var playTrigger by remember { mutableIntStateOf(0) }
  val playhead = rememberPlayhead()
  val intensity = strength.intensity ?: HapticIntensity.Custom(customIntensity)
  val pattern = remember(duration, intensity) { singlePattern(duration, intensity.value) }

  ModuleFrame(
    title = "Single haptic",
    lead = "The block gets wider with the duration and taller with the intensity.",
    onBack = onBack,
    stage = { Trace(pattern, windowMs = 500L, playhead = playhead) },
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
    ValueSlider(
      label = "Duration",
      valueText = "$duration ms",
      value = duration.toFloat(),
      onValueChange = { duration = it.toInt() },
      valueRange = 10f..500f,
      steps = 97,
    )
    Section("Intensity") {
      Choice(Strength.entries, strength, { strength = it }) { option ->
        option.intensity?.let { "${option.name} ${formatFixed(it.value, 2)}" } ?: option.name
      }
      if (strength == Strength.Custom) {
        ValueSlider(
          label = "Custom intensity",
          valueText = formatFixed(customIntensity, 2),
          value = customIntensity,
          onValueChange = { customIntensity = it },
          steps = 99,
        )
      }
    }
    Section("Usage on Android") {
      Choice(HapticUsage.entries, usage, { usage = it }) { it.name }
    }
  }

  // Only the button is a key, so a slider can move without a vibration.
  JindongProvider(usage = usage) {
    Jindong(playTrigger) { Haptic(duration.ms, intensity) }
  }
}
