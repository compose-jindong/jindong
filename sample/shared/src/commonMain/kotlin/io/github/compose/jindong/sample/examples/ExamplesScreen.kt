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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.compose.jindong.sample.components.IconAction
import io.github.compose.jindong.sample.components.JindongIcons
import io.github.compose.jindong.sample.components.NameStrip

/** Vibrations that no fixed pattern can describe, because they follow a value, a motion, or another pattern. */
enum class Example { Slider, Spring, Remix }

/** One example at a time, in the same places as a pattern: code above, wave on the horizon, controls below. */
@Composable
fun ExamplesScreen(onClose: () -> Unit) {
  var example by rememberSaveable { mutableStateOf(Example.Slider) }
  val saved = rememberSaveableStateHolder()
  val close = @Composable { IconAction(JindongIcons.Close, "Close", onClose) }
  val strip = @Composable {
    NameStrip(Example.entries.map { it.name }, example.ordinal, { example = Example.entries[it] }, Modifier.padding(vertical = 10.dp))
  }
  // Not the enum: its hash is another one after the system has killed the app, and the state would be lost.
  saved.SaveableStateProvider(example.name) {
    when (example) {
      Example.Slider -> SliderExample(close, strip)
      Example.Spring -> SpringExample(close, strip)
      Example.Remix -> RemixExample(close, strip)
    }
  }
}

/** The place of the controls. It is equally high in every example, so that the horizon stays where it is. */
@Composable
internal fun Controls(isWide: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
  Column(Modifier.padding(top = 8.dp).heightIn(min = if (isWide) 0.dp else 142.dp), Arrangement.Center, content = content)
}
