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

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.compose.jindong.core.model.HapticPattern
import io.github.compose.jindong.core.model.repeated
import io.github.compose.jindong.core.model.reversed
import io.github.compose.jindong.core.model.scaleIntensity
import io.github.compose.jindong.core.model.timeStretch
import io.github.compose.jindong.sample.components.Headline
import io.github.compose.jindong.sample.components.Horizon
import io.github.compose.jindong.sample.components.WritingColumn
import io.github.compose.jindong.sample.editor.PatternButton
import io.github.compose.jindong.sample.editor.rememberFeel
import io.github.compose.jindong.sample.pattern.recipes
import io.github.compose.jindong.sample.pattern.toPattern
import io.github.compose.jindong.sample.sand.DuneStage
import io.github.compose.jindong.sample.sand.Dunes
import io.github.compose.jindong.sample.theme.JindongTheme

/** What the example can do to a pattern, in the order in which the code does it. */
internal enum class Change(val code: String, val spoken: String, val apply: (HapticPattern) -> HapticPattern) {
  Reversed(".reversed()", "Reversed", { it.reversed() }),
  Slower(".timeStretch(1.5f)", "One and a half times as long", { it.timeStretch(1.5f) }),
  Weaker(".scaleIntensity(0.5f)", "Half as strong", { it.scaleIntensity(0.5f) }),
  Twice(".repeated(2)", "Two times", { it.repeated(2) }),
}

/** One pattern, and what a few functions make of it. A line of the code turns on and off with a tap. */
@Composable
fun RemixExample(close: @Composable () -> Unit, strip: @Composable () -> Unit) {
  val original = remember { recipes.first { it.name == "Celebration" }.score.toPattern() }
  var changes by rememberSaveable { mutableStateOf(listOf(Change.Reversed)) }
  val feel = rememberFeel()
  val pattern = remember(changes) { original.with(changes) }
  Horizon(
    writing = { modifier, isShort ->
      WritingColumn(modifier) {
        Headline("Remix", "Tap a line to turn it on or off", isShort, close)
        Text(
          "celebration",
          Modifier.padding(start = 8.dp, top = 10.dp),
          style = JindongTheme.typography.code,
          color = JindongTheme.colors.codeInk,
        )
        Change.entries.forEach { change ->
          ChangeLine(change, change in changes) { isOn ->
            changes = Change.entries.filter { if (it == change) isOn else it in changes }
            feel.play(original.with(changes))
          }
        }
      }
    },
    wave = { modifier, baseline ->
      DuneStage(
        remember(pattern) { Dunes(pattern) },
        feel.playhead,
        selected = -1,
        modifier.clickable(onClickLabel = "Play") { feel.play(pattern) }.semantics { contentDescription = "Wave of the changed pattern" },
        baseline = baseline,
      )
    },
    ground = { isWide ->
      Controls(isWide) { PatternButton(pattern, feel) }
      strip()
    },
  )
}

internal fun HapticPattern.with(changes: List<Change>): HapticPattern = changes.fold(this) { pattern, change -> change.apply(pattern) }

/** A line that is off looks like a comment. */
@Composable
private fun ChangeLine(change: Change, isOn: Boolean, onChange: (Boolean) -> Unit) {
  val colors = JindongTheme.colors
  Box(
    Modifier
      .fillMaxWidth()
      .toggleable(isOn, role = Role.Switch, onValueChange = onChange)
      .heightIn(min = 44.dp)
      .semantics { contentDescription = change.spoken }
      .padding(start = 22.dp),
    contentAlignment = Alignment.CenterStart,
  ) {
    Text(
      if (isOn) change.code else "// ${change.code}",
      Modifier
        .clip(RoundedCornerShape(8.dp))
        .background(if (isOn) colors.wave else colors.wave.copy(alpha = 0.07f))
        .padding(horizontal = 8.dp, vertical = 5.dp),
      style = JindongTheme.typography.code,
      color = if (isOn) colors.calmUp else colors.codeSoft,
    )
  }
}
