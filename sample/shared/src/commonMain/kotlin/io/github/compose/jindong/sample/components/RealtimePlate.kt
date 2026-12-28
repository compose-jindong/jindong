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
package io.github.compose.jindong.sample.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.compose.jindong.core.ExperimentalJindongApi
import io.github.compose.jindong.core.executor.HapticPlayer
import io.github.compose.jindong.sample.theme.JindongTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** A sand plate that vibrates the device under the finger. Up is stronger, and right is sharper. */
@OptIn(ExperimentalJindongApi::class)
@Composable
fun RealtimePlate(
  player: HapticPlayer,
  modifier: Modifier = Modifier,
  onChange: (intensity: Float, sharpness: Float) -> Unit = { _, _ -> },
) {
  val colors = JindongTheme.colors
  var mode by remember { mutableStateOf(plateModes.first()) }
  var level by remember { mutableFloatStateOf(0f) }
  val scope = rememberCoroutineScope()
  // The sand glows only while the plate vibrates.
  val sand by animateColorAsState(lerp(colors.sand, colors.down, (level * 3f).coerceAtMost(1f)), tween(220))
  Box(
    modifier
      .graphicsLayer {
        val sink = 1f - 0.015f * level
        scaleX = sink
        scaleY = sink
      }
      .clip(RoundedCornerShape(28.dp))
      .background(colors.dish)
      .semantics {
        contentDescription = "Sand plate. Press and drag to vibrate the device."
        onClick("Vibrate briefly") {
          scope.launch {
            level = 0.7f
            player.start(0.7f, 0.5f)
            delay(300)
            player.stop()
            level = 0f
          }
          true
        }
      },
  ) {
    SandPlate(
      mode = mode,
      level = level,
      color = sand,
      modifier = Modifier.fillMaxSize().padding(10.dp),
      onTouch = { sharpness, intensity, isStart ->
        mode = plateModes[(sharpness * plateModes.size).toInt().coerceAtMost(plateModes.lastIndex)]
        level = maxOf(0.05f, intensity)
        if (isStart) player.start(intensity, sharpness) else player.update(intensity, sharpness)
        onChange(intensity, sharpness)
      },
      onRelease = {
        player.stop()
        level = 0f
        onChange(0f, 0f)
      },
    )
  }
}
