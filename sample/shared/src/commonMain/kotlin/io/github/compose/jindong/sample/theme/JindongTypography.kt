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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.compose.jindong.sample.Res
import io.github.compose.jindong.sample.bricolage_grotesque_extrabold
import io.github.compose.jindong.sample.hanken_grotesk_variable
import io.github.compose.jindong.sample.jetbrains_mono_variable
import org.jetbrains.compose.resources.Font

/** Text roles. [value] has fixed-width digits so that a number does not move while it changes. */
@Immutable
data class JindongTypography(
  val wordmark: TextStyle,
  val title: TextStyle,
  val heading: TextStyle,
  val body: TextStyle,
  val label: TextStyle,
  val value: TextStyle,
  val caption: TextStyle,
  val code: TextStyle,
)

/**
 * Hanken Grotesk is a single variable font (wght 400-700). Each weight is a [Font] entry over the
 * same [Res.font.hanken_grotesk_variable] resource, selecting the axis via
 * [FontVariation.weight]. This family is the single swap point if a weight ever fails to resolve on
 * a target.
 */
@Composable
fun hankenGroteskFamily(): FontFamily = FontFamily(
  Font(
    Res.font.hanken_grotesk_variable,
    weight = FontWeight.Normal,
    style = FontStyle.Normal,
    variationSettings = FontVariation.Settings(FontVariation.weight(400)),
  ),
  Font(
    Res.font.hanken_grotesk_variable,
    weight = FontWeight.Medium,
    style = FontStyle.Normal,
    variationSettings = FontVariation.Settings(FontVariation.weight(500)),
  ),
  Font(
    Res.font.hanken_grotesk_variable,
    weight = FontWeight.SemiBold,
    style = FontStyle.Normal,
    variationSettings = FontVariation.Settings(FontVariation.weight(600)),
  ),
  Font(
    Res.font.hanken_grotesk_variable,
    weight = FontWeight.Bold,
    style = FontStyle.Normal,
    variationSettings = FontVariation.Settings(FontVariation.weight(700)),
  ),
)

@Composable
internal fun jindongTypography(): JindongTypography {
  val sans = hankenGroteskFamily()
  fun style(size: Int, line: Int, weight: FontWeight, tracking: Float = 0f) = TextStyle(
    fontFamily = sans,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = line.sp,
    letterSpacing = tracking.em,
  )
  val bricolage = FontFamily(Font(Res.font.bricolage_grotesque_extrabold, weight = FontWeight.ExtraBold))
  fun display(size: Int, line: Int, tracking: Float) = TextStyle(
    fontFamily = bricolage,
    fontWeight = FontWeight.ExtraBold,
    fontSize = size.sp,
    lineHeight = line.sp,
    letterSpacing = tracking.em,
  )
  return JindongTypography(
    wordmark = display(40, 42, -0.03f),
    title = display(25, 30, -0.02f),
    heading = style(17, 22, FontWeight.SemiBold, -0.01f),
    body = style(15, 22, FontWeight.Normal),
    label = style(15, 20, FontWeight.Medium),
    value = style(17, 22, FontWeight.SemiBold).copy(fontFeatureSettings = "tnum"),
    caption = style(13, 18, FontWeight.Normal).copy(fontFeatureSettings = "tnum"),
    code = TextStyle(
      fontFamily = FontFamily(
        Font(
          Res.font.jetbrains_mono_variable,
          weight = FontWeight.Medium,
          variationSettings = FontVariation.Settings(FontVariation.weight(500)),
        ),
      ),
      fontWeight = FontWeight.Medium,
      fontSize = 13.sp,
      lineHeight = 22.sp,
      // Shows -> as it is typed.
      fontFeatureSettings = "liga 0, calt 0",
    ),
  )
}
