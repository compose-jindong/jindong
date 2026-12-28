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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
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

/** The modules from before the redesign, until each of them has moved to one of the three [Place]s. */
@Composable
fun Modules(onClose: () -> Unit) {
  var current by rememberSaveable { mutableStateOf(Screen.Home) }
  val goHome = { current = Screen.Home }
  PlatformBackHandler(enabled = current != Screen.Home, onBack = goHome)
  when (current) {
    Screen.Home -> HomeScreen(onClose, onOpen = { current = it })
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
