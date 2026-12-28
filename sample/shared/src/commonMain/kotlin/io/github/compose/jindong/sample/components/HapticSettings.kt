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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.compose.jindong.sample.editor.GROUND_MARGIN
import io.github.compose.jindong.sample.editor.TaperSlider
import io.github.compose.jindong.sample.theme.JindongTheme

/** Settings of the `JindongProvider` at the root. They apply to every screen. */
@Composable
fun HapticSettings(
  enabled: Boolean,
  onEnabledChange: (Boolean) -> Unit,
  intensityScale: Float,
  onIntensityScaleChange: (Float) -> Unit,
) {
  val colors = JindongTheme.colors
  Column {
    Row(
      Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(enabled, role = Role.Switch, onValueChange = onEnabledChange).padding(horizontal = GROUND_MARGIN),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text("Haptics in this app", style = JindongTheme.typography.heading, color = colors.onDown)
      Switch(
        checked = enabled,
        onCheckedChange = null,
        colors = SwitchDefaults.colors(
          checkedThumbColor = colors.calmDown,
          checkedTrackColor = colors.onDown,
          checkedBorderColor = colors.onDown,
          uncheckedThumbColor = colors.onDown,
          uncheckedTrackColor = colors.calmDown,
          uncheckedBorderColor = colors.onDown,
        ),
      )
    }
    TaperSlider("Strength of everything", percent(intensityScale), intensityScale, onIntensityScaleChange, Modifier.padding(top = 6.dp))
  }
}
