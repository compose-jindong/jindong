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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import io.github.compose.jindong.core.model.HapticPattern
import io.github.compose.jindong.dsl.Clip
import io.github.compose.jindong.rememberHapticPlaybackDiagnostics
import io.github.compose.jindong.sample.components.ActionButton
import io.github.compose.jindong.sample.components.ModuleFrame
import io.github.compose.jindong.sample.components.PlateMode
import io.github.compose.jindong.sample.components.Playhead
import io.github.compose.jindong.sample.components.SandFigure
import io.github.compose.jindong.sample.components.Section
import io.github.compose.jindong.sample.components.TimelineMapper
import io.github.compose.jindong.sample.components.Trace
import io.github.compose.jindong.sample.components.plateModes
import io.github.compose.jindong.sample.components.rememberPlayhead
import io.github.compose.jindong.sample.components.shake
import io.github.compose.jindong.sample.theme.JindongTheme

/** Finished patterns. A tap on a tile plays it. */
@Composable
fun PresetGalleryScreen(onBack: () -> Unit) {
  var selected by remember { mutableStateOf(semanticPresets.first()) }
  var playTrigger by remember { mutableIntStateOf(0) }
  val playhead = rememberPlayhead()
  val pattern = selected.pattern
  val diagnostics = rememberHapticPlaybackDiagnostics(pattern)
  val colors = JindongTheme.colors

  fun play(preset: FeedbackPreset) {
    selected = preset
    playTrigger++
    playhead.play(preset.pattern)
  }

  ModuleFrame(
    title = "Presets",
    lead = "Tap a tile to feel it. The sand shows a busier figure for a pattern with more parts.",
    onBack = onBack,
    stage = {
      Text(selected.name, style = JindongTheme.typography.heading, color = colors.ink)
      Trace(pattern, presetWindow(pattern.durationMs), playhead = playhead, height = 116.dp)
    },
    actions = { ActionButton("Play ${selected.name}", onClick = { play(selected) }, modifier = Modifier.weight(1f)) },
  ) {
    presetGroups.forEach { (title, presets) ->
      Section(title) { TileGrid(presets, selected, playhead, ::play) }
    }
    Section("How this device plays ${selected.name}") {
      val details = buildList {
        add("Backend: ${diagnostics.backend.name.lowercase().replace('_', ' ')}")
        add("Pattern: ${diagnostics.logicalDurationMs} ms. Estimate on this device: ${diagnostics.estimatedNativeDurationMs} ms")
        addAll(diagnostics.approximations.map { it.description })
        diagnostics.unsupportedReason?.let(::add)
      }
      details.forEach { Text(it, style = JindongTheme.typography.body, color = colors.inkSoft) }
    }
  }

  Jindong(playTrigger) { Clip(pattern) }
}

@Composable
private fun TileGrid(
  presets: List<FeedbackPreset>,
  selected: FeedbackPreset,
  playhead: Playhead,
  onPlay: (FeedbackPreset) -> Unit,
) {
  BoxWithConstraints {
    val columns = (maxWidth / 112.dp).toInt().coerceAtLeast(2)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
      presets.chunked(columns).forEach { row ->
        Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          row.forEach { preset ->
            Tile(preset, preset === selected, playhead, { onPlay(preset) }, Modifier.weight(1f).fillMaxHeight())
          }
          repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
        }
      }
    }
  }
}

@Composable
private fun Tile(
  preset: FeedbackPreset,
  isSelected: Boolean,
  playhead: Playhead,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = JindongTheme.colors
  val window = presetWindow(preset.pattern.durationMs)
  val bars = remember(preset) { TimelineMapper.toBars(preset.pattern, window) }
  val content = if (isSelected) colors.onSignal else colors.ink
  Column(
    modifier
      .then(if (isSelected) Modifier.shake(playhead, bars, window) else Modifier)
      .clip(RoundedCornerShape(16.dp))
      .background(if (isSelected) colors.signal else colors.panel)
      .selectable(isSelected, role = Role.Button, onClick = onClick)
      .padding(12.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    SandFigure(figureOf(preset.pattern), content, Modifier.size(56.dp).align(Alignment.CenterHorizontally))
    Column {
      Text(preset.name, style = JindongTheme.typography.label, color = content)
      Text(
        if (preset.pattern.durationMs == 0L) "Instant" else "${preset.pattern.durationMs} ms",
        style = JindongTheme.typography.caption,
        color = if (isSelected) content else colors.inkSoft,
      )
    }
  }
}

private fun figureOf(pattern: HapticPattern): PlateMode = plateModes[(pattern.events.size - 1).coerceIn(0, plateModes.lastIndex)]
