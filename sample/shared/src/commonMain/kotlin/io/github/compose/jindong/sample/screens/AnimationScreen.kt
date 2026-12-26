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

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.unit.dp
import io.github.compose.jindong.animation.animateToWithHaptics
import io.github.compose.jindong.core.model.HapticIntensity
import io.github.compose.jindong.rememberHapticExecutor
import io.github.compose.jindong.sample.components.LabeledSlider
import io.github.compose.jindong.sample.components.PlayButton
import io.github.compose.jindong.sample.components.ScreenDescription
import io.github.compose.jindong.sample.components.VGap
import io.github.compose.jindong.sample.components.formatFixed
import io.github.compose.jindong.sample.theme.Dimens
import io.github.compose.jindong.sample.theme.JindongTheme
import kotlinx.coroutines.launch

/**
 * Animation (handoff 09): a knob springs between two stops, pulsing at each pass over the target and
 * once when it settles. Pressing the button mid-flight retargets the knob and its haptics together.
 */
@Composable
fun AnimationScreen(modifier: Modifier = Modifier) {
  val colors = JindongTheme.colors
  val scope = rememberCoroutineScope()
  val executor = rememberHapticExecutor()
  val knob = remember { Animatable(START) }
  var damping by remember { mutableFloatStateOf(0.3f) }

  Column(modifier = modifier.fillMaxWidth()) {
    ScreenDescription(
      buildAnnotatedString {
        append("Each pass over the target plays a strong pulse, and settling plays a light one. ")
        append("Press again while it moves to send it back.")
      },
    )

    VGap(16.dp)

    Box(
      modifier =
      Modifier
        .fillMaxWidth()
        .height(72.dp)
        .clip(RoundedCornerShape(Dimens.radiusCard))
        .background(colors.surface2),
    ) {
      listOf(START, END).forEach { stop ->
        Box(
          Modifier
            .align(BiasAlignment(stop, 0f))
            .size(width = 2.dp, height = 72.dp)
            .background(colors.border2),
        )
      }
      Box(
        Modifier
          .align(BiasAlignment(knob.value, 0f))
          .size(28.dp)
          .clip(CircleShape)
          .background(colors.accent),
      )
    }

    VGap(18.dp)

    LabeledSlider(
      label = "Damping ratio",
      valueText = formatFixed(damping, 2),
      value = damping,
      onValueChange = { damping = it },
      valueRange = 0.1f..1f,
    )

    VGap(12.dp)

    PlayButton(
      onClick = {
        val target = if (knob.targetValue == START) END else START
        scope.launch {
          knob.animateToWithHaptics(target, executor, spring(damping, stiffness = 200f)) {
            onCrossing(target) { transient(HapticIntensity.STRONG) }
            onSettle { transient(HapticIntensity.LIGHT) }
          }
        }
      },
      text = "Move",
    )
  }
}

// Horizontal alignment bias, leaving room on both sides for the overshoot.
private const val START = -0.5f
private const val END = 0.5f
