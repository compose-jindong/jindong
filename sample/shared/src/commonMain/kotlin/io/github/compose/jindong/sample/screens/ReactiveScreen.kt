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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.compose.jindong.HapticTicks
import io.github.compose.jindong.Jindong
import io.github.compose.jindong.core.model.HapticIntensity
import io.github.compose.jindong.core.model.HapticPattern
import io.github.compose.jindong.core.ms
import io.github.compose.jindong.dsl.Delay
import io.github.compose.jindong.dsl.Haptic
import io.github.compose.jindong.dsl.Repeat
import io.github.compose.jindong.sample.components.ModuleFrame
import io.github.compose.jindong.sample.components.Panel
import io.github.compose.jindong.sample.components.PlayOnChange
import io.github.compose.jindong.sample.components.TimelineBar
import io.github.compose.jindong.sample.components.TimelineMapper
import io.github.compose.jindong.sample.components.Trace
import io.github.compose.jindong.sample.components.ValueSlider
import io.github.compose.jindong.sample.components.formatFixed
import io.github.compose.jindong.sample.components.rememberPlayhead
import io.github.compose.jindong.sample.theme.JindongTheme
import kotlin.math.roundToLong

/** State is the key of `Jindong`, so each change plays the new pattern. */
@Composable
fun ReactiveScreen(onBack: () -> Unit) {
  ModuleFrame(
    title = "Reactive",
    lead = "Move a slider. Jindong plays the new pattern by itself, and stays silent until something changes.",
    onBack = onBack,
  ) {
    ThresholdCase()
    CountCase()
    TwoInputCase()
    TickCase()
  }
}

@Composable
private fun ThresholdCase() {
  var value by remember { mutableIntStateOf(2) }
  val intensity = if (value >= 3) 0.9f else 0.3f
  ReactiveCase(
    title = "Threshold",
    rule = "A value of 3 or more plays a strong vibration. Below 3 it is soft.",
    pattern = remember(intensity) { singlePattern(120, intensity, startMs = 20) },
    windowMs = 600L,
    key = value,
    expected = "intensity ${formatFixed(intensity, 2)}",
    drawn = { bars -> "intensity ${formatFixed(TimelineMapper.intensityOf(bars.first()), 2)}" },
  ) {
    ValueSlider(
      label = "Value",
      valueText = value.toString(),
      value = value.toFloat(),
      onValueChange = { value = it.toInt() },
      valueRange = 0f..5f,
      steps = 4,
    )
  }
  Jindong(value) { Haptic(120.ms, HapticIntensity.Custom(intensity)) }
}

@Composable
private fun CountCase() {
  var count by remember { mutableIntStateOf(3) }
  ReactiveCase(
    title = "Count",
    rule = "The slider sets how many times the vibration repeats.",
    pattern = remember(count) { reactiveCountPattern(count) },
    windowMs = 700L,
    key = count,
    expected = "count $count",
    drawn = { bars -> "count ${bars.size}" },
  ) {
    ValueSlider(
      label = "Repeat count",
      valueText = count.toString(),
      value = count.toFloat(),
      onValueChange = { count = it.toInt() },
      valueRange = 1f..5f,
      steps = 3,
    )
  }
  Jindong(count) {
    Repeat(count) {
      Haptic(60.ms, HapticIntensity.Custom(0.7f))
      Delay(80.ms)
    }
  }
}

@Composable
private fun TwoInputCase() {
  var duration by remember { mutableIntStateOf(160) }
  var intensity by remember { mutableFloatStateOf(0.6f) }
  val window = 600L
  ReactiveCase(
    title = "Two inputs",
    rule = "Both sliders feed one pattern.",
    pattern = remember(duration, intensity) { singlePattern(duration, intensity, startMs = 20) },
    windowMs = window,
    key = duration to intensity,
    expected = "$duration ms at ${formatFixed(intensity, 2)}",
    drawn = { bars ->
      val bar = bars.first()
      "${(bar.widthFraction * window).roundToLong()} ms at ${formatFixed(TimelineMapper.intensityOf(bar), 2)}"
    },
  ) {
    ValueSlider(
      label = "Duration",
      valueText = "$duration ms",
      value = duration.toFloat(),
      onValueChange = { duration = it.toInt() },
      valueRange = 20f..400f,
      steps = 37,
    )
    ValueSlider(
      label = "Intensity",
      valueText = formatFixed(intensity, 2),
      value = intensity,
      onValueChange = { intensity = it },
      steps = 19,
    )
  }
  Jindong(duration, intensity) { Haptic(duration.ms, HapticIntensity.Custom(intensity)) }
}

@Composable
private fun TickCase() {
  var value by remember { mutableFloatStateOf(0.5f) }
  Panel {
    CaseHeader("Ticks", "The slider ticks at every 0.1 in both directions, and is silent in between.")
    ValueSlider(
      label = "Value",
      valueText = formatFixed(value, 2),
      value = value,
      onValueChange = { value = it },
      modifier = Modifier.padding(top = 12.dp),
    )
  }
  HapticTicks(value = { value }, step = 0.1f)
}

/**
 * One reactive example with a check of its own trace.
 *
 * @param expected what the state asks for
 * @param drawn the same text, read back from the drawn blocks. A trace that stops following the state
 * makes the two differ
 */
@Composable
private fun ReactiveCase(
  title: String,
  rule: String,
  pattern: HapticPattern,
  windowMs: Long,
  key: Any,
  expected: String,
  drawn: (List<TimelineBar>) -> String,
  controls: @Composable ColumnScope.() -> Unit,
) {
  val colors = JindongTheme.colors
  val playhead = rememberPlayhead()
  playhead.PlayOnChange(key, pattern = pattern)
  val actual = drawn(remember(pattern, windowMs) { TimelineMapper.toBars(pattern, windowMs) })
  Panel {
    CaseHeader(title, rule)
    Trace(pattern, windowMs, Modifier.padding(top = 14.dp), playhead, height = 84.dp)
    Text(
      if (actual == expected) "State and trace agree: $expected" else "State asks for $expected, but the trace shows $actual",
      style = JindongTheme.typography.caption,
      color = if (actual == expected) colors.inkSoft else colors.downDeep,
      modifier = Modifier.padding(top = 4.dp, bottom = 14.dp),
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), content = controls)
  }
}

@Composable
private fun CaseHeader(title: String, rule: String) {
  Text(title, style = JindongTheme.typography.heading, color = JindongTheme.colors.ink)
  Text(rule, style = JindongTheme.typography.body, color = JindongTheme.colors.inkSoft)
}
