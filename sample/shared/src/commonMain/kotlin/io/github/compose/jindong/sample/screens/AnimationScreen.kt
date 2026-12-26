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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.compose.jindong.animation.animateToWithHaptics
import io.github.compose.jindong.core.model.HapticIntensity
import io.github.compose.jindong.rememberHapticExecutor
import io.github.compose.jindong.sample.components.ActionButton
import io.github.compose.jindong.sample.components.ModuleFrame
import io.github.compose.jindong.sample.components.ValueSlider
import io.github.compose.jindong.sample.components.formatFixed
import io.github.compose.jindong.sample.theme.JindongTheme
import kotlinx.coroutines.launch

/** A weight on a spring. The animation itself times the vibrations. */
@Composable
fun AnimationScreen(onBack: () -> Unit) {
  val colors = JindongTheme.colors
  val scope = rememberCoroutineScope()
  val executor = rememberHapticExecutor()
  val weight = remember { Animatable(START) }
  var damping by remember { mutableFloatStateOf(0.3f) }

  ModuleFrame(
    title = "Animation",
    lead = "Each pass over the target line plays a strong pulse, and coming to rest plays a light one. " +
      "Press again while the weight moves to send it back.",
    onBack = onBack,
    stage = {
      Canvas(
        Modifier.fillMaxWidth().height(188.dp).semantics { contentDescription = "A weight on a spring" },
      ) { drawSpring(weight.value, weight.targetValue, colors.ink, colors.line, colors.signal) }
    },
    actions = {
      ActionButton(
        "Move the weight",
        onClick = {
          val target = if (weight.targetValue == START) END else START
          scope.launch {
            weight.animateToWithHaptics(target, executor, spring(damping, stiffness = 200f)) {
              onCrossing(target) { transient(HapticIntensity.STRONG) }
              onSettle { transient(HapticIntensity.LIGHT) }
            }
          }
        },
        modifier = Modifier.weight(1f),
      )
    },
  ) {
    ValueSlider(
      label = "Damping ratio",
      valueText = formatFixed(damping, 2),
      value = damping,
      onValueChange = { damping = it },
      valueRange = 0.1f..1f,
    )
  }
}

private fun DrawScope.drawSpring(position: Float, target: Float, ink: Color, line: Color, signal: Color) {
  val middle = size.height / 2f
  val weight = Size(44.dp.toPx(), 72.dp.toPx())
  val dash = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 5.dp.toPx()))
  listOf(START, END).forEach { stop ->
    val x = stop * size.width
    val isTarget = stop == target
    drawLine(
      if (isTarget) ink else line,
      Offset(x, 0f),
      Offset(x, size.height),
      strokeWidth = 2.dp.toPx(),
      pathEffect = if (isTarget) null else dash,
    )
  }
  val left = position * size.width - weight.width / 2f
  val coil = Path().apply {
    moveTo(0f, middle)
    val lead = 10.dp.toPx()
    val pitch = (left - lead * 2f) / COILS
    lineTo(lead, middle)
    repeat(COILS) { index ->
      val reach = 20.dp.toPx() * if (index % 2 == 0) -1f else 1f
      lineTo(lead + pitch * (index + 0.5f), middle + reach)
    }
    lineTo(left - lead, middle)
    lineTo(left, middle)
  }
  drawLine(ink, Offset(0f, middle - 40.dp.toPx()), Offset(0f, middle + 40.dp.toPx()), 6.dp.toPx())
  drawPath(coil, ink, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
  drawRoundRect(signal, Offset(left, middle - weight.height / 2f), weight, CornerRadius(10.dp.toPx()))
}

// Fractions of the width, with room on both sides for the overshoot.
private const val START = 0.32f
private const val END = 0.68f
private const val COILS = 12
