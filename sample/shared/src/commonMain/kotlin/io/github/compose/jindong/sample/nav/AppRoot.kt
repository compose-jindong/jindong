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
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import io.github.compose.jindong.sample.screens.AlgebraScreen
import io.github.compose.jindong.sample.screens.AnimationScreen
import io.github.compose.jindong.sample.screens.HomeScreen
import io.github.compose.jindong.sample.screens.IntensityLabScreen
import io.github.compose.jindong.sample.screens.PresetGalleryScreen
import io.github.compose.jindong.sample.screens.ReactiveScreen
import io.github.compose.jindong.sample.screens.RealtimeScreen
import io.github.compose.jindong.sample.screens.RepeatScreen
import io.github.compose.jindong.sample.screens.RepeatWithIndexScreen
import io.github.compose.jindong.sample.screens.SingleHapticScreen
import io.github.compose.jindong.sample.screens.TimingScreen
import io.github.compose.jindong.sample.theme.JindongTheme

/**
 * Switches between Home and one module. The theme follows the system until the user changes it on Home.
 *
 * Android system back returns to Home through [PlatformBackHandler]. iOS has only the back button,
 * because `ComposeUIViewController` provides no navigation event dispatcher for the common `BackHandler`.
 */
@Composable
fun AppRoot(hapticSettings: @Composable () -> Unit) {
  var current by rememberSaveable { mutableStateOf(Screen.Home) }
  var darkOverride by rememberSaveable { mutableStateOf<Boolean?>(null) }
  val isDark = darkOverride ?: isSystemInDarkTheme()
  val savedScreens = rememberSaveableStateHolder()
  val goHome = { current = Screen.Home }

  PlatformBackHandler(enabled = current != Screen.Home, onBack = goHome)

  JindongTheme(darkTheme = isDark) {
    AnimatedContent(current, transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(90)) }) { screen ->
      // Keeps the scroll position of Home while a module is open.
      savedScreens.SaveableStateProvider(screen) {
        when (screen) {
          Screen.Home -> HomeScreen(
            isDark = isDark,
            onToggleTheme = { darkOverride = !isDark },
            onOpen = { current = it },
            hapticSettings = hapticSettings,
          )

          Screen.Single -> SingleHapticScreen(goHome)

          Screen.Intensity -> IntensityLabScreen(goHome)

          Screen.Preset -> PresetGalleryScreen(goHome)

          Screen.Realtime -> RealtimeScreen(goHome)

          Screen.Timing -> TimingScreen(goHome)

          Screen.Repeat -> RepeatScreen(goHome)

          Screen.RepeatIndex -> RepeatWithIndexScreen(goHome)

          Screen.Algebra -> AlgebraScreen(goHome)

          Screen.Reactive -> ReactiveScreen(goHome)

          Screen.Animation -> AnimationScreen(goHome)
        }
      }
    }
  }
}
