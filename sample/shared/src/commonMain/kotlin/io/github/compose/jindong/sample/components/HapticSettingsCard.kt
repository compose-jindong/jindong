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
package io.github.compose.jindong.sample.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.compose.jindong.sample.theme.Dimens

/** App-wide haptics switch and strength, applied through the root `JindongProvider`. */
@Composable
fun HapticSettingsCard(
  enabled: Boolean,
  onEnabledChange: (Boolean) -> Unit,
  intensityScale: Float,
  onIntensityScaleChange: (Float) -> Unit,
  modifier: Modifier = Modifier,
) {
  SectionCard(modifier = modifier, radius = Dimens.radiusBigCard) {
    MonoLabel(text = "HAPTIC SETTINGS")
    VGap(10.dp)
    SegmentedToggle(
      options = listOf("On", "Off"),
      selectedIndex = if (enabled) 0 else 1,
      onSelect = { onEnabledChange(it == 0) },
    )
    VGap(14.dp)
    LabeledSlider(
      label = "Intensity scale",
      valueText = formatFixed(intensityScale, 2),
      value = intensityScale,
      onValueChange = onIntensityScaleChange,
      steps = 19,
    )
  }
}
