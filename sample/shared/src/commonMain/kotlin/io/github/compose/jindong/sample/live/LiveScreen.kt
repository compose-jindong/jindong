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
package io.github.compose.jindong.sample.live

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.compose.jindong.core.ExperimentalJindongApi
import io.github.compose.jindong.rememberHapticPlayer
import io.github.compose.jindong.sample.components.RealtimePlate
import io.github.compose.jindong.sample.phone.silenceReason
import io.github.compose.jindong.sample.theme.JindongTheme

/** A vibration that follows the finger. */
@OptIn(ExperimentalJindongApi::class)
@Composable
fun LiveScreen(modifier: Modifier = Modifier) {
  val colors = JindongTheme.colors
  val silence = silenceReason()
  Column(modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)) {
    Text("Live", Modifier.semantics { heading() }, style = JindongTheme.typography.wordmark, color = colors.ink)
    Text("Press the plate and drag. Up is stronger, right is sharper.", style = JindongTheme.typography.body, color = colors.codeSoft)
    if (silence != null) Text(silence, style = JindongTheme.typography.body, color = colors.codeValue)
    Spacer(Modifier.height(16.dp))
    RealtimePlate(rememberHapticPlayer(), Modifier.weight(1f).fillMaxWidth())
  }
}
