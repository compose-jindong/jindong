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
package io.github.compose.jindong.sample.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import io.github.compose.jindong.sample.pattern.KnobKind
import io.github.compose.jindong.sample.pattern.describe
import io.github.compose.jindong.sample.theme.JindongTheme

/** Changes one number of the code. The track grows thicker like the wave: more is heavier. */
@Composable
fun KnobSlider(
  name: String,
  kind: KnobKind,
  value: Float,
  onChange: (Float) -> Unit,
  onChangeEnd: () -> Unit,
  modifier: Modifier = Modifier,
) {
  TaperSlider(name, kind.describe(value), value, onChange, modifier, kind.range, kind.stepsBetween, onChangeEnd)
}

/** The slider of the orange ground. Its text and the ends of its track line up at a margin of [GROUND_MARGIN]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaperSlider(
  name: String,
  valueText: String,
  value: Float,
  onChange: (Float) -> Unit,
  modifier: Modifier = Modifier,
  range: ClosedFloatingPointRange<Float> = 0f..1f,
  steps: Int = 0,
  onChangeEnd: () -> Unit = {},
) {
  val colors = JindongTheme.colors
  Column(modifier.fillMaxWidth()) {
    Row(Modifier.fillMaxWidth().padding(horizontal = GROUND_MARGIN), Arrangement.SpaceBetween, Alignment.CenterVertically) {
      Text(name, style = JindongTheme.typography.label, color = colors.onDown)
      Text(valueText, style = JindongTheme.typography.value, color = colors.onDown)
    }
    Slider(
      value = value,
      onValueChange = onChange,
      onValueChangeFinished = onChangeEnd,
      valueRange = range,
      steps = steps,
      // Material insets the track by half of the thumb.
      modifier = Modifier.padding(horizontal = GROUND_MARGIN - THUMB / 2).height(44.dp).semantics {
        contentDescription = name
        stateDescription = valueText
      },
      thumb = { Box(Modifier.size(THUMB).clip(CircleShape).background(colors.onDown)) },
      track = { state ->
        val part = (state.value - range.start) / (range.endInclusive - range.start)
        Box(
          Modifier.fillMaxWidth().height(16.dp).drawBehind {
            val taper = taper()
            drawPath(taper, colors.onDown, alpha = 0.32f)
            clipRect(right = part * size.width) { drawPath(taper, colors.onDown) }
          },
        )
      },
    )
  }
}

val GROUND_MARGIN = 20.dp
private val THUMB = 28.dp

private fun DrawScope.taper(): Path = Path().apply {
  val thin = 3.dp.toPx()
  val middle = size.height / 2f
  moveTo(0f, middle - thin / 2f)
  lineTo(size.width - middle, 0f)
  arcTo(Rect(Offset(size.width - size.height, 0f), Size(size.height, size.height)), -90f, 180f, false)
  lineTo(0f, middle + thin / 2f)
  close()
}
