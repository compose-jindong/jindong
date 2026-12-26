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

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import io.github.compose.jindong.core.ExperimentalJindongApi
import io.github.compose.jindong.rememberHapticPlayer
import io.github.compose.jindong.sample.components.LabeledSlider
import io.github.compose.jindong.sample.components.ScreenDescription
import io.github.compose.jindong.sample.components.VGap
import io.github.compose.jindong.sample.components.formatFixed
import io.github.compose.jindong.sample.theme.Dimens
import io.github.compose.jindong.sample.theme.JindongTheme

/** Realtime: one vibration follows the finger. Higher is stronger, further right is sharper. */
@OptIn(ExperimentalJindongApi::class)
@Composable
fun RealtimeScreen(modifier: Modifier = Modifier) {
  val colors = JindongTheme.colors
  val shape = RoundedCornerShape(Dimens.radiusBigCard)
  val player = rememberHapticPlayer()
  var intensity by remember { mutableFloatStateOf(0f) }
  var sharpness by remember { mutableFloatStateOf(0.5f) }
  var sliderIntensity by remember { mutableFloatStateOf(0f) }

  Column(modifier = modifier.fillMaxWidth()) {
    ScreenDescription(
      AnnotatedString(
        "Press and drag in the pad. Up is stronger and right is sharper. Android has no sharpness. " +
          "The vibration ends by itself after 10 seconds without movement.",
      ),
    )

    VGap(16.dp)

    Box(
      modifier =
      Modifier
        .fillMaxWidth()
        .height(280.dp)
        .clip(shape)
        .background(colors.surface)
        .border(Dimens.stroke, colors.border, shape)
        .pointerInput(player) {
          awaitEachGesture {
            fun read(x: Float, y: Float) {
              intensity = (1f - y / size.height).coerceIn(0f, 1f)
              sharpness = (x / size.width).coerceIn(0f, 1f)
            }
            val down = awaitFirstDown()
            // Consume every change so that the scrolling parent does not take over the drag.
            down.consume()
            read(down.position.x, down.position.y)
            player.start(intensity, sharpness)
            try {
              while (true) {
                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
                if (change == null || !change.pressed) break
                change.consume()
                read(change.position.x, change.position.y)
                player.update(intensity, sharpness)
              }
            } finally {
              player.stop()
              intensity = 0f
            }
          }
        },
      contentAlignment = Alignment.BottomCenter,
    ) {
      Box(Modifier.fillMaxWidth().fillMaxHeight(intensity).background(colors.accentBg))
      Text(
        text = "intensity ${formatFixed(intensity, 2)} · sharpness ${formatFixed(sharpness, 2)}",
        style = JindongTheme.typography.monoValue,
        color = colors.text,
        modifier = Modifier.align(Alignment.Center),
      )
    }

    VGap(18.dp)

    // Reachable without a drag on the pad, for example with a screen reader.
    LabeledSlider(
      label = "Intensity (0 stops)",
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
