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
import io.github.compose.jindong.sample.components.HapticSettingsCard
import io.github.compose.jindong.sample.nav.AppRoot

/**
 * Sample entry point. [JindongProvider] sits at the root, once, OUTSIDE the theme/nav switch so the
 * haptic executor survives navigation; [AppRoot] owns the theme and the single-level nav host.
 */
@Composable
fun SampleApp() {
  var hapticsEnabled by rememberSaveable { mutableStateOf(true) }
  var intensityScale by rememberSaveable { mutableFloatStateOf(1f) }

  JindongProvider(enabled = hapticsEnabled, intensityScale = intensityScale) {
    AppRoot(
      hapticSettings = {
        HapticSettingsCard(
          enabled = hapticsEnabled,
          onEnabledChange = { hapticsEnabled = it },
          intensityScale = intensityScale,
          onIntensityScaleChange = { intensityScale = it },
        )
      },
    )
  }
}
