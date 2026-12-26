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
package io.github.compose.jindong.sample.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * Quiet metal colors and one [signal] color for everything that vibrates.
 *
 * [dish] and [sand] are the dark plate that the user plays on, and the grains on it.
 *
 * [signal] only fills shapes that vibrate or start a vibration. It is too light for small text on
 * [plate], so text uses [ink], [inkSoft], or [alert].
 */
@Immutable
data class JindongColors(
  val plate: Color,
  val panel: Color,
  val line: Color,
  val ink: Color,
  val inkSoft: Color,
  val signal: Color,
  val onSignal: Color,
  val alert: Color,
  val dish: Color,
  val sand: Color,
)

internal val lightColors = JindongColors(
  plate = Color(0xFFDFE3E8),
  panel = Color(0xFFEFF2F5),
  line = Color(0xFFB9C0CA),
  ink = Color(0xFF1B1D22),
  inkSoft = Color(0xFF4B515B),
  signal = Color(0xFFFF4B1F),
  onSignal = Color(0xFF1B1D22),
  alert = Color(0xFFA32A08),
  dish = Color(0xFF1B1D22),
  sand = Color(0xFFEEF1F5),
)

internal val darkColors = JindongColors(
  plate = Color(0xFF1A1E26),
  panel = Color(0xFF262C37),
  line = Color(0xFF475060),
  ink = Color(0xFFEEF1F5),
  inkSoft = Color(0xFFAEB6C2),
  signal = Color(0xFFFF5A30),
  onSignal = Color(0xFF1B1D22),
  alert = Color(0xFFFF9A7D),
  dish = Color(0xFF0C0E12),
  sand = Color(0xFFEEF1F5),
)
