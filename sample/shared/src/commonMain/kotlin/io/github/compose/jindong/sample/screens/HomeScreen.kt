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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.compose.jindong.HapticCapabilities
import io.github.compose.jindong.HapticPlatform
import io.github.compose.jindong.core.ExperimentalJindongApi
import io.github.compose.jindong.core.model.HapticPattern
import io.github.compose.jindong.rememberHapticCapabilities
import io.github.compose.jindong.rememberHapticPlayer
import io.github.compose.jindong.sample.components.IconAction
import io.github.compose.jindong.sample.components.JindongIcons
import io.github.compose.jindong.sample.components.MiniTrace
import io.github.compose.jindong.sample.components.RealtimePlate
import io.github.compose.jindong.sample.components.SandFigure
import io.github.compose.jindong.sample.components.plateModes
import io.github.compose.jindong.sample.nav.Screen
import io.github.compose.jindong.sample.nav.ScreenGroup
import io.github.compose.jindong.sample.theme.JindongTheme

/** A plate to play with, the settings for the whole app, and the list of modules. */
@Composable
fun HomeScreen(
  isDark: Boolean,
  onToggleTheme: () -> Unit,
  onOpen: (Screen) -> Unit,
  hapticSettings: @Composable () -> Unit,
  modifier: Modifier = Modifier,
) {
  BoxWithConstraints(
    modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
  ) {
    if (maxWidth > maxHeight) {
      Row(Modifier.fillMaxSize().padding(horizontal = 20.dp), Arrangement.spacedBy(24.dp)) {
        Column(Modifier.weight(1f).fillMaxHeight().navigationBarsPadding().padding(bottom = 16.dp)) {
          TopBar(isDark, onToggleTheme)
          Plate(Modifier.fillMaxWidth().weight(1f))
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = 16.dp)) {
          Modules(onOpen, hapticSettings)
        }
      }
    } else {
      Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        TopBar(isDark, onToggleTheme)
        Plate(Modifier.fillMaxWidth().aspectRatio(1.12f))
        Text(
          "Press the plate and drag. Up is stronger, right is sharper. The sand settles where the plate stands still.",
          style = JindongTheme.typography.body,
          color = JindongTheme.colors.inkSoft,
          modifier = Modifier.padding(top = 14.dp, bottom = 22.dp),
        )
        Modules(onOpen, hapticSettings)
      }
    }
  }
}

@Composable
private fun TopBar(isDark: Boolean, onToggleTheme: () -> Unit) {
  Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
    Text(
      Screen.Home.title,
      style = JindongTheme.typography.wordmark,
      color = JindongTheme.colors.ink,
      modifier = Modifier.weight(1f).semantics { heading() },
    )
    IconAction(
      icon = if (isDark) JindongIcons.Sun else JindongIcons.Moon,
      description = if (isDark) "Use light theme" else "Use dark theme",
      onClick = onToggleTheme,
    )
  }
}

@OptIn(ExperimentalJindongApi::class)
@Composable
private fun Plate(modifier: Modifier) {
  RealtimePlate(rememberHapticPlayer(), modifier)
}

@Composable
private fun ColumnScope.Modules(onOpen: (Screen) -> Unit, hapticSettings: @Composable () -> Unit) {
  val colors = JindongTheme.colors
  val capabilities = rememberHapticCapabilities()
  hapticSettings()
  Text(
    describe(capabilities),
    style = JindongTheme.typography.caption,
    color = if (capabilities.isSupported) colors.inkSoft else colors.alert,
    modifier = Modifier.padding(horizontal = 4.dp, vertical = 12.dp),
  )
  ScreenGroup.entries.forEach { group ->
    Text(
      group.title,
      style = JindongTheme.typography.title,
      color = colors.ink,
      modifier = Modifier.padding(top = 22.dp, bottom = 4.dp).semantics { heading() },
    )
    group.screens.forEachIndexed { index, screen ->
      if (index > 0) HorizontalDivider(color = colors.line)
      ModuleRow(screen, warning = warningFor(screen, capabilities), onClick = { onOpen(screen) })
    }
  }
  Spacer(Modifier.navigationBarsPadding().height(24.dp))
}

@Composable
private fun ModuleRow(screen: Screen, warning: String?, onClick: () -> Unit) {
  val colors = JindongTheme.colors
  Row(
    Modifier
      .fillMaxWidth()
      .heightIn(min = 76.dp)
      .clip(RoundedCornerShape(12.dp))
      .clickable(role = Role.Button, onClick = onClick)
      .padding(vertical = 12.dp),
    horizontalArrangement = Arrangement.spacedBy(16.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(Modifier.weight(1f)) {
      Text(screen.title, style = JindongTheme.typography.heading, color = colors.ink)
      Text(screen.summary, style = JindongTheme.typography.caption, color = colors.inkSoft)
      if (warning != null) Text(warning, style = JindongTheme.typography.caption, color = colors.alert)
    }
    Preview(screen)
  }
}

/** A picture of what the module plays. */
@Composable
private fun Preview(screen: Screen) {
  val colors = JindongTheme.colors
  if (screen == Screen.Realtime) {
    SandFigure(
      plateModes.first(),
      colors.sand,
      Modifier.size(52.dp).clip(RoundedCornerShape(12.dp)).background(colors.dish).padding(3.dp),
      grains = 260,
    )
  } else {
    val pattern = remember(screen) { previewPattern(screen) }
    MiniTrace(pattern, maxOf(400L, pattern.durationMs), Modifier.width(96.dp).height(44.dp))
  }
}

private fun previewPattern(screen: Screen): HapticPattern = when (screen) {
  Screen.Intensity -> staircasePattern()
  Screen.Preset -> celebrationFeedback
  Screen.Timing -> timingPattern(defaultRhythm)
  Screen.Repeat -> repeatPattern(4)
  Screen.RepeatIndex -> repeatIndexPattern(5, RampDirection.Out)
  Screen.Algebra -> algebraBasePattern()
  Screen.Reactive -> reactiveCountPattern(3)
  Screen.Animation -> springPreviewPattern
  else -> singlePattern(durationMs = 200, intensity = 0.8f, startMs = 100)
}

private fun describe(capabilities: HapticCapabilities): String = when {
  !capabilities.isSupported -> "This device cannot vibrate. You can still see every pattern."
  capabilities.platform == HapticPlatform.Ios -> "This device plays every strength and sharpness."
  capabilities.hasAmplitudeControl -> "This device plays every strength."
  else -> "This device vibrates at one strength only."
}

private fun warningFor(screen: Screen, capabilities: HapticCapabilities): String? {
  val hasOneStrength = capabilities.platform == HapticPlatform.Android && !capabilities.hasAmplitudeControl
  val needsStrength = screen == Screen.Intensity || screen == Screen.RepeatIndex
  return if (hasOneStrength && needsStrength) "All strengths feel the same on this device" else null
}
