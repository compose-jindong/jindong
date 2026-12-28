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
package io.github.compose.jindong.sample.nav

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.compose.jindong.sample.components.JindongIcons
import io.github.compose.jindong.sample.editor.PatternScreen
import io.github.compose.jindong.sample.examples.ExamplesScreen
import io.github.compose.jindong.sample.intro.FirstWave
import io.github.compose.jindong.sample.intro.LogoIntro
import io.github.compose.jindong.sample.live.LiveScreen
import io.github.compose.jindong.sample.phone.PhoneScreen
import io.github.compose.jindong.sample.sand.groundSpecks
import io.github.compose.jindong.sample.sand.rememberGrain
import io.github.compose.jindong.sample.theme.JindongTheme

/** The places of the app. */
enum class Place(val label: String, val icon: ImageVector) {
  Patterns("Patterns", JindongIcons.Wave),
  Live("Live", JindongIcons.Touch),
  Phone("This phone", JindongIcons.Phone),
}

/**
 * The app opens on a pattern that is ready to play. System back returns there from the other places, and
 * leaves the app from there. The theme follows the system.
 */
@Composable
fun AppRoot(isLaunchScreenGone: Boolean, launchCorner: Float, opensWithMotion: Boolean, hapticSettings: @Composable () -> Unit) {
  var place by rememberSaveable { mutableStateOf(Place.Patterns) }
  var showsExamples by rememberSaveable { mutableStateOf(false) }
  var hasOpened by rememberSaveable { mutableStateOf(false) }
  var firstWave by remember { mutableStateOf<FirstWave?>(null) }
  val saved = rememberSaveableStateHolder()
  PlatformBackHandler(enabled = place != Place.Patterns) { place = Place.Patterns }
  PlatformBackHandler(enabled = showsExamples) { showsExamples = false }

  JindongTheme(darkTheme = isSystemInDarkTheme()) {
    if (showsExamples) {
      ExamplesScreen(onClose = { showsExamples = false })
      return@JindongTheme
    }
    AnimatedContent(place, transitionSpec = { fadeIn(tween(140)) togetherWith fadeOut(tween(90)) }) { current ->
      // Not the enum: its hash is another one after the system has killed the app, and the state would be lost.
      saved.SaveableStateProvider(current.name) {
        val navigation = @Composable { modifier: Modifier -> Places(current, { place = it }, modifier) }
        when (current) {
          Place.Patterns -> PatternScreen(navigation, onFirstWave = { firstWave = it })

          Place.Live -> TwoGrounds(below = { navigation(Modifier.padding(top = 24.dp)) }) { LiveScreen() }

          Place.Phone -> TwoGrounds(
            below = {
              hapticSettings()
              navigation(Modifier)
            },
          ) { PhoneScreen(onOpenExamples = { showsExamples = true }) }
        }
      }
    }
    if (!hasOpened) LogoIntro(isLaunchScreenGone, firstWave.takeIf { opensWithMotion }, launchCorner, onDone = { hasOpened = true })
  }
}

/** The grounds of the logo: yellow above for what you read, orange below for the thumb. */
@Composable
private fun TwoGrounds(below: @Composable ColumnScope.() -> Unit, above: @Composable () -> Unit) {
  val colors = JindongTheme.colors
  val specks = rememberGrain(groundSpecks)
  val insets = WindowInsets.safeDrawing
  Column(Modifier.fillMaxSize().background(colors.calmUp).background(specks)) {
    Box(Modifier.weight(1f).windowInsetsPadding(insets.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))) { above() }
    Column(
      Modifier
        .fillMaxWidth()
        .background(colors.calmDown)
        .background(specks)
        .windowInsetsPadding(insets.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)),
      content = below,
    )
  }
}

@Composable
private fun Places(current: Place, onSelect: (Place) -> Unit, modifier: Modifier) {
  val color = JindongTheme.colors.onDown
  Row(modifier.fillMaxWidth().selectableGroup().padding(horizontal = 12.dp)) {
    Place.entries.forEach { place ->
      val isCurrent = place == current
      val tint = if (isCurrent) color else color.copy(alpha = 0.88f)
      Column(
        Modifier.weight(1f).heightIn(min = 52.dp).selectable(isCurrent, role = Role.Tab) { onSelect(place) }.padding(bottom = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Box(Modifier.size(width = 28.dp, height = 3.dp).clip(CircleShape).background(if (isCurrent) color else color.copy(alpha = 0f)))
        Icon(place.icon, contentDescription = null, Modifier.padding(top = 5.dp).size(20.dp), tint)
        Text(
          place.label,
          style = JindongTheme.typography.caption,
          fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
          color = tint,
          maxLines = 1,
        )
      }
    }
  }
}
