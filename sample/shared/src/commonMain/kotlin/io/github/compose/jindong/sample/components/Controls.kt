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

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import io.github.compose.jindong.sample.theme.JindongTheme

private val controlShape = RoundedCornerShape(14.dp)

/** A large button. It sinks while it is pressed. On a [Panel], [secondaryColor] must differ from the panel. */
@Composable
fun ActionButton(
  text: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  icon: ImageVector? = JindongIcons.Play,
  isPrimary: Boolean = true,
  secondaryColor: Color = JindongTheme.colors.lavender,
) {
  val colors = JindongTheme.colors
  val interaction = remember { MutableInteractionSource() }
  val isPressed by interaction.collectIsPressedAsState()
  val content = if (isPrimary) colors.onDown else colors.ink
  Row(
    modifier
      .graphicsLayer { translationY = if (isPressed) 2.dp.toPx() else 0f }
      .height(60.dp)
      .clip(controlShape)
      .background(if (isPrimary) colors.down else secondaryColor)
      .clickable(interaction, indication = null, role = Role.Button, onClick = onClick)
      .padding(horizontal = 18.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    if (icon != null) Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(18.dp))
    Text(text, style = JindongTheme.typography.heading, color = content, maxLines = 1)
  }
}

/** A square button with only an icon. */
@Composable
fun IconAction(icon: ImageVector, description: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
  Box(
    modifier
      .size(48.dp)
      .clip(controlShape)
      .clickable(role = Role.Button, onClick = onClick)
      .semantics { contentDescription = description },
    contentAlignment = Alignment.Center,
  ) {
    Icon(icon, contentDescription = null, tint = JindongTheme.colors.ink, modifier = Modifier.size(22.dp))
  }
}

/** Exactly one of [options]. The buttons wrap to the next line when they do not fit. */
@Composable
fun <T> Choice(
  options: List<T>,
  selected: T,
  onSelect: (T) -> Unit,
  modifier: Modifier = Modifier,
  label: (T) -> String = { it.toString() },
) {
  val colors = JindongTheme.colors
  FlowRow(
    modifier.fillMaxWidth().selectableGroup(),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    options.forEach { option ->
      val isSelected = option == selected
      Box(
        Modifier
          .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
          .clip(controlShape)
          .background(if (isSelected) colors.ink else colors.lavender)
          .selectable(isSelected, role = Role.RadioButton) { onSelect(option) }
          .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
      ) {
        Text(label(option), style = JindongTheme.typography.label, color = if (isSelected) colors.paper else colors.ink)
      }
    }
  }
}

/** A slider with its name and current value above the track. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ValueSlider(
  label: String,
  valueText: String,
  value: Float,
  onValueChange: (Float) -> Unit,
  modifier: Modifier = Modifier,
  valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
  steps: Int = 0,
) {
  val colors = JindongTheme.colors
  Column(modifier.fillMaxWidth()) {
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
      Text(label, style = JindongTheme.typography.label, color = colors.ink)
      Text(valueText, style = JindongTheme.typography.value, color = colors.ink)
    }
    Slider(
      value = value,
      onValueChange = onValueChange,
      valueRange = valueRange,
      steps = steps,
      modifier = Modifier.semantics {
        contentDescription = label
        stateDescription = valueText
      },
      thumb = {
        Box(Modifier.size(width = 12.dp, height = 34.dp).clip(RoundedCornerShape(6.dp)).background(colors.ink))
      },
      track = { state ->
        val fraction = (state.value - valueRange.start) / (valueRange.endInclusive - valueRange.start)
        Box(
          Modifier.fillMaxWidth().height(34.dp).drawBehind {
            val y = size.height / 2f
            val x = fraction * size.width
            drawLine(colors.line, Offset(0f, y), Offset(size.width, y), 3.dp.toPx(), StrokeCap.Round)
            if (x > 0f) drawLine(colors.down, Offset(0f, y), Offset(x, y), 8.dp.toPx(), StrokeCap.Round)
          },
        )
      },
    )
  }
}

/** Groups controls on a raised surface. */
@Composable
fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
  Column(
    modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(JindongTheme.colors.lavender).padding(18.dp),
    content = content,
  )
}

/** Formats a number with a fixed count of decimals, without the JVM-only `String.format`. */
fun formatFixed(value: Float, decimals: Int): String {
  var scale = 1
  repeat(decimals) { scale *= 10 }
  val scaled = (value * scale + if (value >= 0f) 0.5f else -0.5f).toLong()
  if (decimals == 0) return scaled.toString()
  val fraction = (if (scaled < 0) -scaled else scaled) % scale
  return "${scaled / scale}.${fraction.toString().padStart(decimals, '0')}"
}

fun percent(value: Float): String = "${formatFixed(value * 100f, 0)}%"
