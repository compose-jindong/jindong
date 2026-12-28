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

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.compose.jindong.sample.theme.JindongTheme

private val controlShape = RoundedCornerShape(14.dp)

/** A square button with only an icon. */
@Composable
fun IconAction(icon: ImageVector, description: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
  Box(
    modifier
      .size(48.dp)
      .clip(controlShape)
      .clickable(role = Role.Button, onClick = onClick)
      .semantics { contentDescription = description },
    contentAlignment = Alignment.Center,
  ) {
    Icon(icon, contentDescription = null, tint = JindongTheme.colors.ink, modifier = Modifier.size(22.dp))
  }
}

/** Formats a number with a fixed count of decimals, without the JVM-only `String.format`. */
fun formatFixed(value: Float, decimals: Int): String {
  var scale = 1
  repeat(decimals) { scale *= 10 }
  val scaled = (value * scale + if (value >= 0f) 0.5f else -0.5f).toLong()
  if (decimals == 0) return scaled.toString()
  val fraction = (if (scaled < 0) -scaled else scaled) % scale
  return "${scaled / scale}.${fraction.toString().padStart(decimals, '0')}"
}

fun percent(value: Float): String = "${formatFixed(value * 100f, 0)}%"
