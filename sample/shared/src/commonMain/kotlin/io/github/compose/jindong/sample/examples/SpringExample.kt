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

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.compose.jindong.animation.animateToWithHaptics
import io.github.compose.jindong.core.dsl.buildHapticPattern
import io.github.compose.jindong.core.model.HapticIntensity
import io.github.compose.jindong.core.ms
import io.github.compose.jindong.rememberHapticExecutor
import io.github.compose.jindong.sample.components.FeelButton
import io.github.compose.jindong.sample.components.Headline
import io.github.compose.jindong.sample.components.Horizon
import io.github.compose.jindong.sample.components.WritingColumn
import io.github.compose.jindong.sample.components.formatFixed
import io.github.compose.jindong.sample.editor.TaperSlider
import io.github.compose.jindong.sample.sand.DuneStage
import io.github.compose.jindong.sample.sand.Dunes
import io.github.compose.jindong.sample.sand.Strikes
import io.github.compose.jindong.sample.theme.JindongTheme
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

// Places of the hill, as parts of the width. Both leave room for a wide swing.
private const val LEFT = 0.3f
private const val RIGHT = 0.7f

private const val SPAN_MS = 1000f
private const val WIDTH_MS = 150

private fun code(damping: Float) = """
place.animateToWithHaptics(
  target, executor,
  spring(dampingRatio = ${formatFixed(damping, 2)}f, stiffness = 200f),
) {
  onCrossing(target) {
    transient(HapticIntensity.STRONG)
  }
  onSettle {
    transient(HapticIntensity.LIGHT)
  }
}"""

/** The library leaves out a crossing that is slower than this part of the quickest one. So does the sand. */
private const val SLOWEST_CROSSING = 0.1f

/** A heap of sand on a spring. The motion itself times the vibrations. */
@Composable
fun SpringExample(close: @Composable () -> Unit, strip: @Composable () -> Unit) {
  val scope = rememberCoroutineScope()
  val executor = rememberHapticExecutor()
  val place = remember { Animatable(LEFT) }
  val strikes = remember { Strikes() }
  var bounce by rememberSaveable { mutableFloatStateOf(0.75f) }

  LaunchedEffect(place) {
    var last = place.value
    var line = place.targetValue
    var quickest = 0f
    snapshotFlow { place.value }.collect { now ->
      if (line != place.targetValue) {
        line = place.targetValue
        quickest = 0f
      }
      val speed = abs(place.velocity)
      if ((last < line) != (now < line) && last != line) {
        quickest = maxOf(quickest, speed)
        if (speed >= quickest * SLOWEST_CROSSING) strikes.hit(0)
      }
      last = now
    }
  }
  // Without animations the value jumps to the target, and the library plays nothing.
  val moves = scope.coroutineContext[MotionDurationScale]?.scaleFactor != 0f
  val push = {
    val target = if (place.targetValue == LEFT) RIGHT else LEFT
    scope.launch {
      place.animateToWithHaptics(target, executor, spring(dampingRatio = 1f - bounce, stiffness = 200f)) {
        onCrossing(target) { transient(HapticIntensity.STRONG) }
        onSettle { transient(HapticIntensity.LIGHT) }
      }
    }
    Unit
  }

  val colors = JindongTheme.colors
  Horizon(
    writing = { modifier, isShort ->
      WritingColumn(modifier) {
        Headline("Spring", "You feel it pass the line, and come to rest", isShort, close)
        CodeText(code(1f - bounce), Modifier.padding(start = 8.dp, top = 12.dp, bottom = 12.dp))
      }
    },
    wave = { modifier, baseline ->
      val dash = remember { PathEffect.dashPathEffect(floatArrayOf(10f, 10f)) }
      DuneStage(
        heapAt(place.value),
        strikes,
        selected = -1,
        modifier
          .semantics { contentDescription = "A heap of sand that swings around a line" }
          .drawBehind {
            val x = place.targetValue * size.width
            drawLine(colors.wave, Offset(x, 0f), Offset(x, size.height * baseline), 2.dp.toPx(), pathEffect = dash)
          },
        baseline,
      )
    },
    ground = { isWide ->
      val slider = @Composable { modifier: Modifier ->
        TaperSlider("Bounce", formatFixed(bounce, 2), bounce, { bounce = it }, modifier, range = 0f..0.9f)
      }
      val button = @Composable { modifier: Modifier -> FeelButton("Push it", if (moves) "Push again while it swings" else "Animations are off, so nothing swings", push, modifier) }
      if (isWide) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          slider(Modifier.weight(0.42f))
          button(Modifier.weight(0.58f))
        }
      } else {
        Controls {
          slider(Modifier)
          button(Modifier.padding(top = 4.dp))
        }
      }
      strip()
    },
  )
}

/** One hill with its middle at [place], from 0 at the left edge to 1 at the right edge. */
private fun heapAt(place: Float): Dunes {
  val middle = Dunes.timeAt(place, SPAN_MS)
  val start = (middle - WIDTH_MS / 2f).roundToInt().coerceAtLeast(0)
  return Dunes(
    buildHapticPattern {
      delay(start.ms)
      haptic(WIDTH_MS.ms, HapticIntensity.STRONG)
    },
    SPAN_MS,
  )
}
