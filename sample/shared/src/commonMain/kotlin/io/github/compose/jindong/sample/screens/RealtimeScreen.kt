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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.compose.jindong.core.ExperimentalJindongApi
import io.github.compose.jindong.rememberHapticPlayer
import io.github.compose.jindong.sample.components.ModuleFrame
import io.github.compose.jindong.sample.components.RealtimePlate
import io.github.compose.jindong.sample.components.Section
import io.github.compose.jindong.sample.components.ValueSlider
import io.github.compose.jindong.sample.components.formatFixed
import io.github.compose.jindong.sample.theme.JindongTheme

/** One vibration that changes while it plays. */
@OptIn(ExperimentalJindongApi::class)
@Composable
fun RealtimeScreen(onBack: () -> Unit) {
  val colors = JindongTheme.colors
  val player = rememberHapticPlayer()
  var intensity by remember { mutableFloatStateOf(0f) }
  var sharpness by remember { mutableFloatStateOf(0f) }
  var sliderIntensity by remember { mutableFloatStateOf(0f) }

  ModuleFrame(
    title = "Realtime",
    lead = "Press the plate and drag. Up is stronger and right is sharper. Android has no sharpness. " +
      "The vibration ends by itself after 10 seconds without movement.",
    onBack = onBack,
    stage = {
      RealtimePlate(
        player,
        Modifier.fillMaxWidth().height(300.dp),
        onChange = { newIntensity, newSharpness ->
          intensity = newIntensity
          sharpness = newSharpness
        },
      )
      Row(Modifier.fillMaxWidth().padding(top = 10.dp), Arrangement.SpaceBetween) {
        Text("Intensity ${formatFixed(intensity, 2)}", style = JindongTheme.typography.value, color = colors.ink)
        Text("Sharpness ${formatFixed(sharpness, 2)}", style = JindongTheme.typography.value, color = colors.ink)
      }
    },
  ) {
    // Reachable without a drag on the plate, for example with a screen reader.
    Section("Without the plate") {
      ValueSlider(
        label = "Intensity, 0 stops",
        valueText = formatFixed(sliderIntensity, 2),
        value = sliderIntensity,
        onValueChange = {
          sliderIntensity = it
          when {
            it == 0f -> player.stop()
            player.isActive -> player.update(it, 0.5f)
            else -> player.start(it, 0.5f)
          }
        },
      )
    }
  }
}
