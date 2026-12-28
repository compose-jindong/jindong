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
package io.github.compose.jindong.sample.examples

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import io.github.compose.jindong.sample.theme.JindongTheme

private val calls = Regex("""\b[A-Za-z]+(?=\(| \{)""")

/** Code that only shows how to do it. The names of calls have their own color. */
@Composable
fun CodeText(code: String, modifier: Modifier = Modifier) {
  val colors = JindongTheme.colors
  val text = remember(code, colors) {
    buildAnnotatedString {
      append(code.trim())
      calls.findAll(code.trim()).forEach { addStyle(SpanStyle(colors.codeCall), it.range.first, it.range.last + 1) }
    }
  }
  // A long line scrolls sideways, because code that breaks inside a word is hard to read.
  Text(
    text,
    modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
    style = JindongTheme.typography.code,
    color = colors.codeInk,
    softWrap = false,
  )
}
