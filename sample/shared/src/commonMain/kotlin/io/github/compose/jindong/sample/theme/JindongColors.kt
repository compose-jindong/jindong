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
 * The colors of the Jindong logo, with the same names and values as on the documentation site. Each one
 * has a meaning, so the app does not take its colors from the wallpaper:
 *
 * - Yellow ([calmUp]) is what you write.
 * - Violet ([wave], [ink]) is the wave and the words.
 * - Orange ([down], [calmDown]) is what you feel.
 *
 * Text lies on the calm version of a color.
 */
@Immutable
data class JindongColors(
  val paper: Color,
  val ink: Color,
  val inkSoft: Color,
  val line: Color,
  val lavender: Color,
  val calmUp: Color,
  val down: Color,
  val downDeep: Color,
  val calmDown: Color,
  val onDown: Color,
  val wave: Color,
  /** A plate for loose sand, and the sand on it. */
  val dish: Color,
  val sand: Color,
  val codeInk: Color,
  val codeSoft: Color,
  val codeCall: Color,
  val codeValue: Color,
  /** Grains on the wave, from dark to light. */
  val waveGrains: List<Color>,
)

internal val lightColors = JindongColors(
  paper = Color(0xFFFFFFFF),
  ink = Color(0xFF230A36),
  inkSoft = Color(0xFF5F4E6D),
  line = Color(0xFFECE1DA),
  lavender = Color(0xFFF6F2F9),
  calmUp = Color(0xFFFFECBE),
  down = Color(0xFFCC4127),
  downDeep = Color(0xFFA8301B),
  calmDown = Color(0xFFB53121),
  onDown = Color(0xFFFFFAEA),
  wave = Color(0xFF2A0E3F),
  dish = Color(0xFF2A0E3F),
  sand = Color(0xFFFFDC97),
  codeInk = Color(0xFF230A36),
  codeSoft = Color(0xFF75614B),
  codeCall = Color(0xFF63289A),
  codeValue = Color(0xFFA8301B),
  waveGrains = listOf(Color(0xFF12041D), Color(0xFF4B1F72), Color(0xFF8A45AE)),
)

internal val darkColors = JindongColors(
  paper = Color(0xFF150720),
  ink = Color(0xFFF4ECF8),
  inkSoft = Color(0xFFB9A7C7),
  line = Color(0xFF35214A),
  lavender = Color(0xFF20102F),
  calmUp = Color(0xFF1A0829),
  down = Color(0xFFA52C1B),
  downDeep = Color(0xFFFF9D80),
  calmDown = Color(0xFF7A1B12),
  onDown = Color(0xFFFFFAEA),
  wave = Color(0xFFFFD382),
  dish = Color(0xFF260E3A),
  sand = Color(0xFFFFD382),
  codeInk = Color(0xFFFDEECB),
  codeSoft = Color(0xFFA793B3),
  codeCall = Color(0xFFFFD382),
  codeValue = Color(0xFFFF9D80),
  waveGrains = listOf(Color(0xFFE58A2B), Color(0xFFFFEBBB), Color(0xFFFFFAEA)),
)
