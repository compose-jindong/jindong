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

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.compose.jindong.HapticTicks
import io.github.compose.jindong.core.dsl.buildHapticPattern
import io.github.compose.jindong.core.model.HapticIntensity
import io.github.compose.jindong.core.ms
import io.github.compose.jindong.sample.components.Headline
import io.github.compose.jindong.sample.components.Horizon
import io.github.compose.jindong.sample.components.WritingColumn
import io.github.compose.jindong.sample.components.percent
import io.github.compose.jindong.sample.editor.TaperSlider
import io.github.compose.jindong.sample.sand.DuneStage
import io.github.compose.jindong.sample.sand.Dunes
import io.github.compose.jindong.sample.sand.Strikes
import kotlin.math.floor

private const val NOTCHES = 10
private const val CODE = """
Slider(volume, { volume = it })
HapticTicks(
  value = { volume },
  step = 0.1f,
)"""

/** A value that ticks at each notch. */
@Composable
fun SliderExample(close: @Composable () -> Unit, strip: @Composable () -> Unit) {
  var volume by rememberSaveable { mutableFloatStateOf(0.55f) }
  HapticTicks(value = { volume }, step = 1f / NOTCHES)

  // The picture has one hill for each notch. It shakes the hills that the value crosses.
  val dunes = remember {
    Dunes(
      buildHapticPattern {
        repeat(NOTCHES) {
          haptic(40.ms, HapticIntensity.Custom(0.6f))
          delay(60.ms)
        }
      },
    )
  }
  val strikes = remember { Strikes() }
  Horizon(
    writing = { modifier, isShort ->
      WritingColumn(modifier) {
        Headline("Slider", "A tick each time the value passes a notch", isShort, close)
        CodeText(CODE, Modifier.padding(start = 8.dp, top = 12.dp, bottom = 12.dp))
      }
    },
    wave = { modifier, baseline ->
      DuneStage(dunes, strikes, notch(volume) - 1, modifier.semantics { contentDescription = "Ten hills, one for each notch" }, baseline)
    },
    ground = { isWide ->
      Controls(isWide) {
        TaperSlider(
          name = "Volume",
          valueText = percent(volume),
          value = volume,
          onChange = { new ->
            val from = notch(volume)
            val to = notch(new)
            // Several notches at once play one tick, so only the last hill shakes.
            if (from != to) strikes.hit(if (to > from) to - 1 else to)
            volume = new
          },
        )
      }
      strip()
    },
  )
}

/** How many notches lie at or below [value]. */
internal fun notch(value: Float): Int = floor(value * NOTCHES + 0.0001f).toInt()
