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
package io.github.compose.jindong.sample

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import io.github.compose.jindong.JindongProvider
import io.github.compose.jindong.sample.components.HapticSettings
import io.github.compose.jindong.sample.nav.AppRoot

/**
 * Sample entry point. [JindongProvider] is outside the navigation so that the haptic executor
 * survives a screen change.
 *
 * @param isLaunchScreenGone false while the launch screen of the platform still covers the window. The logo
 * on it opens into the first screen after that
 * @param launchCorner radius of that logo, as a part of its size
 * @param opensWithMotion false if the logo has to fade instead. Android has a duration scale of 0 for this
 */
@Composable
fun SampleApp(isLaunchScreenGone: Boolean = true, launchCorner: Float = 0.5f, opensWithMotion: Boolean = true) {
  var hapticsEnabled by rememberSaveable { mutableStateOf(true) }
  var intensityScale by rememberSaveable { mutableFloatStateOf(1f) }

  JindongProvider(enabled = hapticsEnabled, intensityScale = intensityScale) {
    AppRoot(
      isLaunchScreenGone = isLaunchScreenGone,
      launchCorner = launchCorner,
      opensWithMotion = opensWithMotion,
      hapticSettings = {
        HapticSettings(
          enabled = hapticsEnabled,
          onEnabledChange = { hapticsEnabled = it },
          intensityScale = intensityScale,
          onIntensityScaleChange = { intensityScale = it },
        )
      },
    )
  }
}
