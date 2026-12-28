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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.compose.jindong.Jindong
import io.github.compose.jindong.core.model.HapticIntensity
import io.github.compose.jindong.core.ms
import io.github.compose.jindong.dsl.Delay
import io.github.compose.jindong.dsl.Haptic
import io.github.compose.jindong.dsl.Sequence
import io.github.compose.jindong.sample.components.ActionButton
import io.github.compose.jindong.sample.components.ModuleFrame
import io.github.compose.jindong.sample.components.Panel
import io.github.compose.jindong.sample.components.Section
import io.github.compose.jindong.sample.components.Trace
import io.github.compose.jindong.sample.components.ValueSlider
import io.github.compose.jindong.sample.components.rememberPlayhead
import io.github.compose.jindong.sample.theme.JindongTheme

/** A rhythm built from taps and pauses. */
@Composable
fun TimingScreen(onBack: () -> Unit) {
  val nodes = remember { mutableStateListOf(*defaultRhythm.toTypedArray()) }
  var selected by remember { mutableIntStateOf(1) }
  var playTrigger by remember { mutableIntStateOf(0) }
  val playhead = rememberPlayhead()
  val rhythm = nodes.toList()
  val pattern = remember(rhythm) { timingPattern(rhythm) }

  fun add(node: Node) {
    nodes.add(node)
    selected = nodes.lastIndex
  }

  ModuleFrame(
    title = "Timing",
    lead = "Select a part to change its length. A longer pause leaves a wider gap between the blocks.",
    onBack = onBack,
    stage = { Trace(pattern, timingWindow(pattern.durationMs.toInt()), playhead = playhead) },
    actions = {
      ActionButton(
        "Play rhythm",
        onClick = {
          playTrigger++
          playhead.play(pattern)
        },
        modifier = Modifier.weight(1f),
      )
    },
  ) {
    FlowRow(
      Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      nodes.forEachIndexed { index, node ->
        NodeButton(node, isSelected = index == selected, onClick = { selected = index })
      }
    }
    val node = nodes[selected]
    val isTap = node.type == NodeType.Tap
    Panel {
      ValueSlider(
        label = if (isTap) "Tap duration" else "Pause length",
        valueText = "${node.ms} ms",
        value = node.ms.toFloat(),
        onValueChange = { nodes[selected] = node.copy(ms = it.toInt()) },
        valueRange = if (isTap) 10f..120f else 20f..600f,
        steps = if (isTap) 10 else 57,
      )
      if (nodes.size > 1) {
        ActionButton(
          if (isTap) "Remove this tap" else "Remove this pause",
          onClick = {
            nodes.removeAt(selected)
            selected = (selected - 1).coerceAtLeast(0)
          },
          modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
          icon = null,
          isPrimary = false,
          secondaryColor = JindongTheme.colors.paper,
        )
      }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      ActionButton("Add tap", { add(Node(NodeType.Tap, 30)) }, Modifier.weight(1f), icon = null, isPrimary = false)
      ActionButton("Add pause", { add(Node(NodeType.Pause, 100)) }, Modifier.weight(1f), icon = null, isPrimary = false)
    }
  }

  Jindong(playTrigger) {
    Sequence {
      rhythm.forEach { node ->
        when (node.type) {
          NodeType.Tap -> Haptic(node.ms.ms, HapticIntensity.Custom(TAP_INTENSITY))
          NodeType.Pause -> Delay(node.ms.ms)
        }
      }
    }
  }
}

@Composable
private fun NodeButton(node: Node, isSelected: Boolean, onClick: () -> Unit) {
  val colors = JindongTheme.colors
  val isTap = node.type == NodeType.Tap
  Row(
    Modifier
      .heightIn(min = 48.dp)
      .clip(RoundedCornerShape(14.dp))
      .background(if (isSelected) colors.ink else colors.lavender)
      .selectable(isSelected, role = Role.RadioButton, onClick = onClick)
      .padding(horizontal = 14.dp),
    horizontalArrangement = Arrangement.spacedBy(10.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(
      Modifier
        .size(width = if (isTap) 7.dp else 18.dp, height = if (isTap) 22.dp else 3.dp)
        .clip(RoundedCornerShape(3.dp))
        .background(if (isTap) colors.down else colors.inkSoft),
    )
    Text(
      "${node.type.name} ${node.ms}",
      style = JindongTheme.typography.label,
      color = if (isSelected) colors.paper else colors.ink,
    )
  }
}
