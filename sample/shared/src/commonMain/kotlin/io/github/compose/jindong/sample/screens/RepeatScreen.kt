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
package io.github.compose.jindong.sample.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import io.github.compose.jindong.Jindong
import io.github.compose.jindong.core.model.HapticIntensity
import io.github.compose.jindong.core.ms
import io.github.compose.jindong.dsl.Delay
import io.github.compose.jindong.dsl.Haptic
import io.github.compose.jindong.dsl.Repeat
import io.github.compose.jindong.dsl.RepeatForever
import io.github.compose.jindong.sample.components.ActionButton
import io.github.compose.jindong.sample.components.Choice
import io.github.compose.jindong.sample.components.JindongIcons
import io.github.compose.jindong.sample.components.ModuleFrame
import io.github.compose.jindong.sample.components.Section
import io.github.compose.jindong.sample.components.Trace
import io.github.compose.jindong.sample.components.ValueSlider
import io.github.compose.jindong.sample.components.rememberPlayhead
import io.github.compose.jindong.sample.theme.JindongTheme

/** One unit, played a fixed number of times or until the user stops it. */
@Composable
fun RepeatScreen(onBack: () -> Unit) {
  var isEndless by remember { mutableStateOf(false) }
  var isRinging by remember { mutableStateOf(false) }
  var count by remember { mutableIntStateOf(4) }
  var playTrigger by remember { mutableIntStateOf(0) }
  val playhead = rememberPlayhead()
  val pattern = remember(isEndless, count) { if (isEndless) ringingPattern else repeatPattern(count) }

  ModuleFrame(
    title = "Repeat",
    lead = if (isEndless) {
      "One short vibration, then a ring that goes on until you stop it or leave this screen."
    } else {
      "A 60 ms vibration and a 90 ms pause make one unit."
    },
    onBack = onBack,
    stage = { Trace(pattern, windowMs = if (isEndless) 3000L else 1500L, playhead = playhead) },
    actions = {
      ActionButton(
        when {
          !isEndless -> "Play"
          isRinging -> "Stop ringing"
          else -> "Start ringing"
        },
        onClick = {
          if (isEndless) isRinging = !isRinging else playTrigger++
          if (isEndless && !isRinging) playhead.stop() else playhead.play(pattern)
        },
        modifier = Modifier.weight(1f),
        icon = if (isRinging) JindongIcons.Close else JindongIcons.Play,
      )
    },
  ) {
    Choice(
      options = listOf(false, true),
      selected = isEndless,
      onSelect = {
        isEndless = it
        isRinging = false
        playhead.stop()
      },
    ) { if (it) "Repeat forever" else "Repeat a number of times" }
    if (!isEndless) {
      ValueSlider(
        label = "Count",
        valueText = count.toString(),
        value = count.toFloat(),
        onValueChange = { count = it.toInt() },
        valueRange = 1f..10f,
        steps = 8,
      )
    }
  }

  Jindong(playTrigger) {
    Repeat(count) {
      Haptic(60.ms, HapticIntensity.Custom(UNIT_INTENSITY))
      Delay(90.ms)
    }
  }
  // The loop ends when this leaves the composition.
  if (isRinging) {
    Jindong(Unit, playOnInitialComposition = true) {
      Haptic(100.ms, HapticIntensity.STRONG)
      Delay(200.ms)
      RepeatForever {
        Haptic(400.ms)
        Delay(600.ms)
      }
    }
  }
}
