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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.compose.jindong.Jindong
import io.github.compose.jindong.core.model.HapticIntensity
import io.github.compose.jindong.core.ms
import io.github.compose.jindong.dsl.Delay
import io.github.compose.jindong.dsl.Haptic
import io.github.compose.jindong.dsl.Sequence
import io.github.compose.jindong.sample.components.ActionButton
import io.github.compose.jindong.sample.components.JindongIcons
import io.github.compose.jindong.sample.components.MiniTrace
import io.github.compose.jindong.sample.components.ModuleFrame
import io.github.compose.jindong.sample.components.Panel
import io.github.compose.jindong.sample.components.Section
import io.github.compose.jindong.sample.components.TimelineMapper
import io.github.compose.jindong.sample.components.Trace
import io.github.compose.jindong.sample.components.ValueSlider
import io.github.compose.jindong.sample.components.formatFixed
import io.github.compose.jindong.sample.components.rememberPlayhead
import io.github.compose.jindong.sample.components.shake
import io.github.compose.jindong.sample.theme.JindongTheme

/** Four strengths with the same length. */
@Composable
fun IntensityLabScreen(onBack: () -> Unit) {
  var customIntensity by remember { mutableFloatStateOf(0.6f) }
  var playAll by remember { mutableIntStateOf(0) }
  var playOne by remember { mutableIntStateOf(0) }
  var playedIntensity by remember { mutableStateOf<HapticIntensity>(HapticIntensity.LIGHT) }
  val playhead = rememberPlayhead()
  val staircase = remember { staircasePattern() }

  fun play(intensity: HapticIntensity) {
    playedIntensity = intensity
    playOne++
  }

  ModuleFrame(
    title = "Intensity",
    lead = "Every vibration here takes 100 ms. Only the strength changes.",
    onBack = onBack,
    stage = { Trace(staircase, windowMs = staircase.durationMs + 20L, playhead = playhead) },
    actions = {
      ActionButton(
        "Play all four",
        onClick = {
          playAll++
          playhead.play(staircase)
        },
        modifier = Modifier.weight(1f),
      )
    },
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
      presetStrengths.chunked(2).forEach { pair ->
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          pair.forEach { strength ->
            StrengthPad(strength, onPlay = { play(it) }, modifier = Modifier.weight(1f))
          }
        }
      }
    }
    Panel {
      ValueSlider(
        label = "Custom intensity",
        valueText = formatFixed(customIntensity, 2),
        value = customIntensity,
        onValueChange = { customIntensity = it },
        steps = 99,
      )
      ActionButton(
        "Play custom",
        onClick = { play(HapticIntensity.Custom(customIntensity)) },
        modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
        isPrimary = false,
        secondaryColor = JindongTheme.colors.paper,
      )
    }
  }

  Jindong(playAll) {
    Sequence {
      presetStrengths.forEachIndexed { index, strength ->
        Delay(if (index == 0) 20.ms else 80.ms)
        Haptic(100.ms, checkNotNull(strength.intensity))
      }
    }
  }
  Jindong(playOne) { Haptic(100.ms, playedIntensity) }
}

@Composable
private fun StrengthPad(strength: Strength, onPlay: (HapticIntensity) -> Unit, modifier: Modifier = Modifier) {
  val colors = JindongTheme.colors
  val intensity = checkNotNull(strength.intensity)
  val playhead = rememberPlayhead()
  val pattern = remember(intensity) { singlePattern(100, intensity.value) }
  val bars = remember(pattern) { TimelineMapper.toBars(pattern, pattern.durationMs) }
  Row(
    modifier
      .shake(playhead, bars, pattern.durationMs)
      .clip(RoundedCornerShape(16.dp))
      .background(colors.lavender)
      .clickable(role = Role.Button, onClickLabel = "Play") {
        onPlay(intensity)
        playhead.play(pattern)
      }
      .heightIn(min = 88.dp)
      .padding(14.dp),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    MiniTrace(pattern, pattern.durationMs, Modifier.width(26.dp).height(60.dp))
    Column {
      Text(strength.name, style = JindongTheme.typography.heading, color = colors.ink)
      Text(formatFixed(intensity.value, 2), style = JindongTheme.typography.caption, color = colors.inkSoft)
    }
  }
}
