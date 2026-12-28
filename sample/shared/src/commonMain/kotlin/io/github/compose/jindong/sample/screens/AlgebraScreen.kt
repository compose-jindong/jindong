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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import io.github.compose.jindong.Jindong
import io.github.compose.jindong.dsl.Clip
import io.github.compose.jindong.sample.components.ActionButton
import io.github.compose.jindong.sample.components.Choice
import io.github.compose.jindong.sample.components.ModuleFrame
import io.github.compose.jindong.sample.components.Section
import io.github.compose.jindong.sample.components.Trace
import io.github.compose.jindong.sample.components.rememberPlayhead
import io.github.compose.jindong.sample.theme.JindongTheme

/** A pattern and its transformed copy on one time axis. */
@Composable
fun AlgebraScreen(onBack: () -> Unit) {
  val colors = JindongTheme.colors
  val base = remember { algebraBasePattern() }
  var transform by remember { mutableStateOf(AlgebraTransform.Reverse) }
  var playBase by remember { mutableIntStateOf(0) }
  var playResult by remember { mutableIntStateOf(0) }
  val basePlayhead = rememberPlayhead()
  val resultPlayhead = rememberPlayhead()
  val result = remember(transform) { transform.apply(base) }
  val window = algebraWindow(maxOf(base.durationMs, result.durationMs))

  ModuleFrame(
    title = "Pattern algebra",
    lead = "Both traces use the same time axis, so you can see what the function did.",
    onBack = onBack,
    stage = {
      Text("Base", style = JindongTheme.typography.label, color = colors.ink)
      Trace(base, window, playhead = basePlayhead, height = 84.dp)
      Text(
        "Result",
        style = JindongTheme.typography.label,
        color = colors.ink,
        modifier = Modifier.padding(top = 12.dp),
      )
      Trace(result, window, playhead = resultPlayhead, height = 84.dp)
    },
    actions = {
      ActionButton(
        "Base",
        onClick = {
          playBase++
          resultPlayhead.stop()
          basePlayhead.play(base)
        },
        modifier = Modifier.weight(1f),
        isPrimary = false,
      )
      ActionButton(
        "Result",
        onClick = {
          playResult++
          basePlayhead.stop()
          resultPlayhead.play(result)
        },
        modifier = Modifier.weight(1f),
      )
    },
  ) {
    Text(
      transform.expression,
      style = JindongTheme.typography.code,
      color = colors.ink,
      modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(colors.lavender).padding(16.dp),
    )
    Choice(AlgebraTransform.entries, transform, { transform = it }) { it.label }
  }

  Jindong(playBase) { Clip(base) }
  Jindong(playResult) { Clip(result) }
}
