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
package io.github.compose.jindong.sample.phone

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.compose.jindong.core.executor.HapticApproximationKind
import io.github.compose.jindong.core.executor.HapticCapabilities
import io.github.compose.jindong.core.model.HapticPattern
import io.github.compose.jindong.rememberHapticCapabilities
import io.github.compose.jindong.rememberHapticPlaybackDiagnostics
import io.github.compose.jindong.sample.components.JindongIcons
import io.github.compose.jindong.sample.editor.rememberFeel
import io.github.compose.jindong.sample.pattern.recipes
import io.github.compose.jindong.sample.pattern.toPattern
import io.github.compose.jindong.sample.sand.Dunes
import io.github.compose.jindong.sample.sand.MiniWave
import io.github.compose.jindong.sample.theme.JindongTheme

/** What this phone can do, and what it does instead of the rest. A row plays its pattern. */
@Composable
fun PhoneScreen(onOpenModules: () -> Unit, modifier: Modifier = Modifier) {
  val colors = JindongTheme.colors
  val capabilities = rememberHapticCapabilities()
  val feel = rememberFeel()
  Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp)) {
    Text("This phone", Modifier.semantics { heading() }, style = JindongTheme.typography.wordmark, color = colors.ink)
    Text(describe(capabilities), style = JindongTheme.typography.body, color = colors.codeSoft)
    if (capabilities.isSupported) {
      Text(
        "Feel nothing? Check vibration and touch feedback in the settings of the phone.",
        style = JindongTheme.typography.body,
        color = colors.codeSoft,
      )
    }
    Row(
      Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(role = Role.Button, onClick = onOpenModules),
      Arrangement.SpaceBetween,
      Alignment.CenterVertically,
    ) {
      Text("More examples: timing, repeat, animation", Modifier.weight(1f), style = JindongTheme.typography.heading, color = colors.codeCall)
      Icon(JindongIcons.ChevronLeft, contentDescription = null, Modifier.size(20.dp).rotate(180f), colors.codeCall)
    }
    recipes.forEach { recipe ->
      val pattern = remember(recipe) { recipe.score.toPattern() }
      PatternRow(recipe.name, pattern, onPlay = { feel.toggle(pattern) })
    }
  }
}

@Composable
private fun PatternRow(name: String, pattern: HapticPattern, onPlay: () -> Unit) {
  val colors = JindongTheme.colors
  // A fallback alone cannot be felt. What it changes is in the other kinds.
  val changes = rememberHapticPlaybackDiagnostics(pattern).lossesOf(pattern).filter { it != HapticApproximationKind.BackendFallback }.map { it.explanation }
  HorizontalDivider(color = colors.ink.copy(alpha = 0.12f))
  Row(
    Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(role = Role.Button, onClickLabel = "Play", onClick = onPlay).padding(vertical = 8.dp),
    Arrangement.spacedBy(16.dp),
    Alignment.CenterVertically,
  ) {
    Column(Modifier.weight(1f)) {
      Text(name, style = JindongTheme.typography.heading, color = colors.ink)
      changes.forEach { Text(it, style = JindongTheme.typography.caption, color = colors.codeSoft) }
    }
    MiniWave(remember(pattern) { Dunes(pattern) }, Modifier.size(width = 84.dp, height = 32.dp))
  }
}

private fun describe(capabilities: HapticCapabilities): String = when {
  !capabilities.isSupported -> "It cannot vibrate. The waves show every pattern."
  capabilities.hasAmplitudeControl -> "Its motor plays every strength."
  else -> "Its motor only turns on and off, so every strength feels the same."
}
