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

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier

private val LocalJindongColors = staticCompositionLocalOf<JindongColors> { error("Wrap content in JindongTheme { }.") }

private val LocalJindongTypography =
  staticCompositionLocalOf<JindongTypography> { error("Wrap content in JindongTheme { }.") }

/** Provides colors and text styles, and paints the plate behind [content]. */
@Composable
fun JindongTheme(darkTheme: Boolean, content: @Composable () -> Unit) {
  val colors = if (darkTheme) darkColors else lightColors
  CompositionLocalProvider(
    LocalJindongColors provides colors,
    LocalJindongTypography provides jindongTypography(),
  ) {
    Box(modifier = Modifier.fillMaxSize().background(colors.plate)) { content() }
  }
}

object JindongTheme {
  val colors: JindongColors
    @Composable
    @ReadOnlyComposable
    get() = LocalJindongColors.current

  val typography: JindongTypography
    @Composable
    @ReadOnlyComposable
    get() = LocalJindongTypography.current
}
