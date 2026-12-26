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
package io.github.compose.jindong.sample.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * A vibration mode of a square plate. Sand on a vibrating plate collects where the plate stands still,
 * and draws the figure of the mode. These are the figures that Ernst Chladni described.
 */
data class PlateMode(val m: Int, val n: Int, val sign: Int = 1)

/** Figures from calm to busy. The first one is the Jindong logo. */
val plateModes: List<PlateMode> = listOf(
  PlateMode(1, 2, -1),
  PlateMode(1, 3),
  PlateMode(2, 3),
  PlateMode(2, 4, -1),
  PlateMode(1, 4),
  PlateMode(3, 4, -1),
  PlateMode(3, 5),
)

// Sand at rest keeps a loose edge instead of a thin line.
private const val REST_PULL = 0.3f
private const val REST_JITTER = 0.045f

/** Grains with positions from 0 to 1, stored as x, y pairs. */
internal class Sand(count: Int, seed: Int) {
  val positions = FloatArray(count * 2)
  private val random = Random(seed)

  init {
    for (i in positions.indices) positions[i] = random.nextFloat()
  }

  /** Moves every grain toward the still lines of [mode], and scatters it by [jitter] where the plate moves. */
  fun step(mode: PlateMode, pull: Float, jitter: Float) {
    val a = mode.m * PI.toFloat()
    val b = mode.n * PI.toFloat()
    for (i in positions.indices step 2) {
      val x = positions[i]
      val y = positions[i + 1]
      val level = cos(b * x) * cos(a * y) + mode.sign * cos(a * x) * cos(b * y)
      val dx = -b * sin(b * x) * cos(a * y) - mode.sign * a * sin(a * x) * cos(b * y)
      val dy = -a * cos(b * x) * sin(a * y) - mode.sign * b * cos(a * x) * sin(b * y)
      val scale = pull * level / (dx * dx + dy * dy + 1f)
      val hop = jitter * (0.5f + abs(level))
      positions[i] = bounce(x - (scale * dx).coerceIn(-0.03f, 0.03f) + (random.nextFloat() - 0.5f) * hop)
      positions[i + 1] = bounce(y - (scale * dy).coerceIn(-0.03f, 0.03f) + (random.nextFloat() - 0.5f) * hop)
    }
  }

  /** Throws a random [share] of the grains anywhere, so that a new figure fills evenly. */
  fun scatter(share: Float) {
    repeat((positions.size / 2 * share).toInt()) {
      val grain = random.nextInt(positions.size / 2) * 2
      positions[grain] = random.nextFloat()
      positions[grain + 1] = random.nextFloat()
    }
  }

  fun settle(mode: PlateMode) {
    repeat(40) { step(mode, pull = 0.5f, jitter = 0.03f) }
    repeat(6) { step(mode, pull = REST_PULL, jitter = REST_JITTER) }
  }

  private fun bounce(value: Float): Float = when {
    value < 0f -> -value
    value > 1f -> 2f - value
    else -> value
  }
}

/**
 * Sand on a plate that vibrates while it is touched.
 *
 * @param level strength of the vibration from 0 to 1. Sand moves only while this is above 0
 * @param onTouch receives the position from 0 to 1 on press and on every move, with y pointing up
 * @param onRelease called when the finger leaves the plate
 */
@Composable
fun SandPlate(
  mode: PlateMode,
  level: Float,
  color: Color,
  modifier: Modifier = Modifier,
  grains: Int = 2600,
  onTouch: ((x: Float, y: Float, isStart: Boolean) -> Unit)? = null,
  onRelease: () -> Unit = {},
) {
  val sand = remember { Sand(grains, seed = 7).apply { settle(mode) } }
  var frame by remember { mutableIntStateOf(0) }
  val currentMode by rememberUpdatedState(mode)
  val currentLevel by rememberUpdatedState(level)
  LaunchedEffect(level > 0f) {
    if (currentLevel > 0f) {
      while (true) {
        withFrameMillis { }
        sand.scatter(share = 0.01f + 0.02f * currentLevel)
        sand.step(currentMode, pull = 0.2f, jitter = REST_JITTER + 0.06f * currentLevel)
        frame++
      }
    } else if (frame > 0) {
      repeat(40) {
        withFrameMillis { }
        sand.step(currentMode, REST_PULL, REST_JITTER)
        frame++
      }
    }
  }
  val touch by rememberUpdatedState(onTouch)
  val release by rememberUpdatedState(onRelease)
  val gestures =
    if (onTouch == null) {
      Modifier
    } else {
      Modifier.pointerInput(Unit) {
        awaitEachGesture {
          fun report(x: Float, y: Float, isStart: Boolean) {
            touch?.invoke((x / size.width).coerceIn(0f, 1f), (1f - y / size.height).coerceIn(0f, 1f), isStart)
          }
          val down = awaitFirstDown()
          // Consume every change so that a scrolling parent does not take over the drag.
          down.consume()
          report(down.position.x, down.position.y, true)
          try {
            while (true) {
              val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
              if (change == null || !change.pressed) break
              change.consume()
              report(change.position.x, change.position.y, false)
            }
          } finally {
            release()
          }
        }
      }
    }
  val scaled = remember { FloatArray(sand.positions.size) }
  val paint = remember { Paint() }
  Canvas(modifier.then(gestures)) {
    frame
    drawSand(sand, scaled, paint, color, 2.2.dp)
  }
}

/** The settled figure of [mode] as a small picture. */
@Composable
fun SandFigure(mode: PlateMode, color: Color, modifier: Modifier = Modifier, grains: Int = 420) {
  val sand = remember(mode, grains) { Sand(grains, seed = 3).apply { settle(mode) } }
  val scaled = remember(sand) { FloatArray(sand.positions.size) }
  val paint = remember { Paint() }
  Canvas(modifier) { drawSand(sand, scaled, paint, color, 1.6.dp) }
}

private fun DrawScope.drawSand(sand: Sand, scaled: FloatArray, paint: Paint, color: Color, grain: Dp) {
  for (i in scaled.indices step 2) {
    scaled[i] = sand.positions[i] * size.width
    scaled[i + 1] = sand.positions[i + 1] * size.height
  }
  paint.color = color
  paint.strokeWidth = grain.toPx()
  paint.strokeCap = StrokeCap.Round
  drawIntoCanvas { it.drawRawPoints(PointMode.Points, scaled, paint) }
}
