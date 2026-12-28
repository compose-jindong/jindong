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
package io.github.compose.jindong.sample.sand

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.unit.dp
import io.github.compose.jindong.sample.components.Playhead
import io.github.compose.jindong.sample.theme.JindongColors
import io.github.compose.jindong.sample.theme.JindongTheme
import kotlinx.coroutines.flow.filter
import kotlin.coroutines.coroutineContext
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt
import kotlin.random.Random

/** Where the quiet line lies, as a part of the height. */
const val BASELINE = 0.7f

/** How high a full hill is, and how thick it is, as parts of the height. */
private const val SWING = 0.5f
private const val WEIGHT = 0.2f

/** Thickness of the sand at rest. */
internal val RESTING = 3.5.dp

/**
 * The wave of a pattern between its two grounds. The hill that the device plays right now lights up,
 * and sand jumps off it and falls back. Frames are drawn only until the sand is at rest.
 *
 * @param selected index of the hill that the user changes, or -1
 * @param showsPull whether arrows over that hill say that it can be pulled. They never show while it shakes
 * @param baseline where the quiet line lies, as a part of the height
 */
@Composable
fun DuneStage(dunes: Dunes, playhead: Playhead, selected: Int, modifier: Modifier = Modifier, showsPull: Boolean = false, baseline: Float = BASELINE) {
  val motion = remember { SandMotion() }
  var frame by remember { mutableIntStateOf(0) }
  val currentDunes by rememberUpdatedState(dunes)
  LaunchedEffect(playhead) {
    snapshotFlow { playhead.isPlaying && playhead.shakes }.filter { it }.collect {
      var last = withFrameNanos { it }
      do {
        val now = withFrameNanos { it }
        val isMoving = motion.advance(currentDunes, playhead.positionMs, playhead.isPlaying, (now - last) / 1e9f)
        last = now
        frame++
      } while (isMoving)
      motion.rest()
      frame++
    }
  }
  Dune(dunes, motion, { frame }, { playhead.positionMs.takeIf { playhead.isPlaying } }, selected, modifier, showsPull, baseline)
}

/** Vibrations that nothing plans ahead, such as the tick of a slider. */
@Stable
class Strikes {
  internal var count by mutableIntStateOf(0)
    private set
  private val hills = mutableListOf<Int>()

  /** Call this when the device vibrates for the hill with this index. */
  fun hit(hill: Int) {
    hills += hill
    count++
  }

  internal fun drain(): List<Int> = hills.toList().also { hills.clear() }
}

/** A wave whose hills vibrate one by one, when [strikes] says so. */
@Composable
fun DuneStage(dunes: Dunes, strikes: Strikes, selected: Int, modifier: Modifier = Modifier, baseline: Float = BASELINE) {
  val motion = remember { SandMotion() }
  var frame by remember { mutableIntStateOf(0) }
  val currentDunes by rememberUpdatedState(dunes)
  LaunchedEffect(strikes) {
    // Nothing shakes if the user turned off animations.
    val shakes = coroutineContext[MotionDurationScale]?.scaleFactor != 0f
    snapshotFlow { strikes.count }.collect {
      var last = withFrameNanos { it }
      do {
        strikes.drain().forEach { hill -> if (shakes) currentDunes.hills.getOrNull(hill)?.let { motion.strike(currentDunes, it) } }
        val now = withFrameNanos { it }
        val isMoving = motion.settle((now - last) / 1e9f)
        last = now
        frame++
      } while (isMoving)
    }
  }
  Dune(dunes, motion, { frame }, { null }, selected, modifier, showsPull = false, baseline)
}

@Composable
private fun Dune(
  dunes: Dunes,
  motion: SandMotion,
  frame: () -> Int,
  positionMs: () -> Float?,
  selected: Int,
  modifier: Modifier,
  showsPull: Boolean,
  baseline: Float,
) {
  val colors = JindongTheme.colors
  val painter = remember { DunePainter() }
  val specks = rememberGrain(groundSpecks)
  Canvas(modifier) {
    frame()
    with(painter) { draw(dunes, motion, positionMs(), selected, colors, specks, baseline) }
    if (showsPull && positionMs() == null && !motion.isMoving) drawPull(dunes, selected, colors, baseline)
  }
}

/** The wave of a pattern as a small picture. */
@Composable
fun MiniWave(dunes: Dunes, modifier: Modifier = Modifier, color: Color = JindongTheme.colors.wave) {
  val band = remember { Path() }
  Canvas(modifier) {
    val step = size.width / (SAMPLES - 1)
    val resting = 1.5.dp.toPx()
    fun middle(i: Int) = size.height * (0.72f - 0.5f * dunes.center[i])
    fun half(i: Int) = max(dunes.thickness[i] * size.height * 0.28f, resting) / 2f
    band.rewind()
    band.moveTo(0f, middle(0) - half(0))
    for (i in 1 until SAMPLES) band.lineTo(i * step, middle(i) - half(i))
    for (i in SAMPLES - 1 downTo 0) band.lineTo(i * step, middle(i) + half(i))
    band.close()
    drawPath(band, color)
  }
}

/** Fills [middle] with the height of the wave at each sample, in pixels from the top of a stage with this [size]. */
internal fun Dunes.lay(middle: FloatArray, size: Size, baseline: Float) {
  for (i in 0 until SAMPLES) middle[i] = size.height * (baseline - center[i] * SWING)
}

/** Fills [half] with half of the thickness of the wave whose height is [middle]. */
internal fun Dunes.weigh(middle: FloatArray, half: FloatArray, size: Size, resting: Float) {
  val step = size.width / (SAMPLES - 1)
  for (i in 0 until SAMPLES) {
    // A steep slope is drawn taller, so that the band is equally heavy across its own direction.
    val slope = (middle[min(i + 1, SAMPLES - 1)] - middle[max(i - 1, 0)]) / (2f * step)
    val stretch = min(sqrt(1f + slope * slope), 2.4f)
    // Sand at rest runs from edge to edge.
    half[i] = max(thickness[i] * size.height * WEIGHT * stretch, resting) / 2f
  }
  soften(half, 3, passes = 2)
}

/** Holds the buffers, so that a frame allocates nothing large. */
private class DunePainter {
  private val top = FloatArray(SAMPLES)
  private val bottom = FloatArray(SAMPLES)
  private val middle = FloatArray(SAMPLES)
  private val half = FloatArray(SAMPLES)
  private val stir = FloatArray(SAMPLES)
  private val ground = Path()
  private val band = Path()
  private val stratum = Path()
  private val body = List(3) { Grains(count = 500, seed = 5 + it) }
  private val fringe = Grains(count = 2200, seed = 9)
  private var sand = emptyList<FlyingGrains>()
  private val paint = Paint().apply { strokeCap = StrokeCap.Square }

  fun DrawScope.draw(dunes: Dunes, motion: SandMotion, positionMs: Float?, selected: Int, colors: JindongColors, specks: Brush, baselinePart: Float) {
    val baseline = size.height * baselinePart
    val swing = size.height * SWING
    val weight = size.height * WEIGHT
    for (i in 0 until SAMPLES) {
      // The first moment is eased in, so that the wave does not tear where the pattern is now.
      stir[i] = motion.force[i] * exp(-6f * motion.ago[i]) * min(1f, motion.ago[i] / 0.02f)
      val shake = if (stir[i] > 0f) 1f + 0.22f * stir[i] * cos(60f * motion.ago[i]) else 1f
      middle[i] = baseline - dunes.center[i] * swing * shake
    }
    val resting = RESTING.toPx()
    dunes.weigh(middle, half, size, resting)
    for (i in 0 until SAMPLES) {
      top[i] = middle[i] - half[i]
      bottom[i] = middle[i] + half[i]
    }
    trace()
    drawPath(ground, Brush.verticalGradient(listOf(colors.down, colors.calmDown), baseline - swing / 2f, size.height))
    drawPath(ground, specks)
    drawPath(band, colors.wave)
    // The hill that the slider changes has a lighter color, like its number in the code.
    dunes.hills.getOrNull(selected)?.let { hill ->
      clipRect(dunes.fractionAt(hill.startMs) * size.width, 0f, dunes.fractionAt(hill.endMs) * size.width, size.height) {
        drawPath(band, colors.waveGrains[1])
      }
    }
    drawStrata(resting, colors)
    drawPlaying(dunes, motion, positionMs, colors)

    paint.strokeWidth = 1.25.dp.toPx()
    drawIntoCanvas { canvas ->
      body.forEachIndexed { tone, grains ->
        paint.color = colors.waveGrains[tone]
        grains.place(size.width) { sample, depth -> bottom[sample] + (top[sample] - bottom[sample]) * depth }
        canvas.drawRawPoints(PointMode.Points, grains.points, paint)
      }
      paint.color = colors.wave
      fringe.place(size.width) { sample, depth ->
        // Most grains lie close to the wave, on both sides of it. They spread where it shakes.
        val away = abs(depth * 2f - 1f).pow(3) * min(weight * 0.45f, half[sample] * 1.6f) * (1f + 3f * stir[sample])
        if (depth < 0.62f) top[sample] - away else bottom[sample] + away * 0.7f
      }
      canvas.drawRawPoints(PointMode.Points, fringe.points, paint)
      if (motion.isMoving) drawFlying(canvas, motion, baseline, swing, weight, colors)
    }
  }

  private fun DrawScope.drawFlying(canvas: Canvas, motion: SandMotion, baseline: Float, swing: Float, weight: Float, colors: JindongColors) {
    val count = min(9000, (size.width.toDp().value * 6).toInt()) / colors.waveGrains.size
    if (sand.firstOrNull()?.count != count) sand = colors.waveGrains.indices.map { FlyingGrains(count, seed = 21 + it) }
    sand.forEachIndexed { tone, grains ->
      paint.color = colors.waveGrains[tone]
      paint.strokeWidth = (1.1f + 0.45f * tone).dp.toPx()
      grains.place(size.width, swing, motion) { baseline - motion.launch[it] * swing - weight / 2f }
      canvas.drawRawPoints(PointMode.Points, grains.points, paint)
    }
  }

  private fun DrawScope.trace() {
    ground.rewind()
    band.rewind()
    val step = size.width / (SAMPLES - 1)
    ground.moveTo(0f, (top[0] + bottom[0]) / 2f)
    band.moveTo(0f, top[0])
    for (i in 1 until SAMPLES) {
      ground.lineTo(i * step, (top[i] + bottom[i]) / 2f)
      band.lineTo(i * step, top[i])
    }
    for (i in SAMPLES - 1 downTo 0) band.lineTo(i * step, bottom[i])
    band.close()
    ground.lineTo(size.width, size.height + 1f)
    ground.lineTo(0f, size.height + 1f)
    ground.close()
  }

  /** Layers inside the wave, as in the logo. They run together where the wave is thin. */
  private fun DrawScope.drawStrata(resting: Float, colors: JindongColors) {
    val step = size.width / (SAMPLES - 1)
    STRATA.forEach { depth ->
      stratum.rewind()
      var isDown = false
      for (i in 0 until SAMPLES) {
        val y = middle[i] + half[i] * depth
        if (half[i] < resting * 1.6f) {
          isDown = false
        } else if (isDown) {
          stratum.lineTo(i * step, y)
        } else {
          stratum.moveTo(i * step, y)
          isDown = true
        }
      }
      drawPath(stratum, colors.waveGrains[2], alpha = 0.55f, style = Stroke(1.5.dp.toPx(), cap = StrokeCap.Round))
    }
  }

  private fun DrawScope.drawPlaying(dunes: Dunes, motion: SandMotion, positionMs: Float?, colors: JindongColors) {
    val glow = colors.waveGrains.last()
    dunes.hills.forEach { hill ->
      val isPlaying = positionMs != null && positionMs >= hill.startMs && positionMs < hill.endMs
      val end = (dunes.fractionAt(hill.endMs) * SAMPLES).toInt().coerceIn(1, SAMPLES) - 1
      val alpha = if (isPlaying) 0.75f else 0.75f * exp(-6f * motion.ago[end])
      if (alpha > 0.02f) {
        clipRect(dunes.fractionAt(hill.startMs) * size.width, 0f, dunes.fractionAt(hill.endMs) * size.width, size.height) {
          drawPath(band, glow, alpha)
        }
      }
    }
  }
}

/** Two arrows over the hill at rest: it moves up and down. */
private fun DrawScope.drawPull(dunes: Dunes, selected: Int, colors: JindongColors, baseline: Float) {
  val hill = dunes.hills.getOrNull(selected) ?: return
  val x = dunes.fractionAt((hill.startMs + hill.endMs) / 2f) * size.width
  val crest = size.height * (baseline - hill.strength * SWING - WEIGHT / 2f)
  val arm = 6.dp.toPx()
  val y = max(crest - 32.dp.toPx(), 14.dp.toPx())
  for (up in floatArrayOf(1f, -1f)) {
    val tip = Offset(x, y - up * 11.dp.toPx())
    val foot = tip.y + up * arm
    drawLine(colors.wave, Offset(x - arm, foot), tip, 2.5.dp.toPx(), StrokeCap.Round)
    drawLine(colors.wave, Offset(x + arm, foot), tip, 2.5.dp.toPx(), StrokeCap.Round)
  }
}

/** Grains that belong to the wave. Each one keeps its place. */
private class Grains(private val count: Int, seed: Int) {
  private val random = Random(seed)
  private val home = FloatArray(count) { random.nextFloat() }
  private val depth = FloatArray(count) { random.nextFloat() }
  val points = FloatArray(count * 2)

  inline fun place(width: Float, height: (sample: Int, depth: Float) -> Float) {
    for (i in 0 until count) {
      val sample = (home[i] * (SAMPLES - 1)).toInt()
      points[i * 2] = home[i] * width
      points[i * 2 + 1] = height(sample, depth[i])
    }
  }
}

/** Grains that a vibration throws up. They start when the pattern passes them, and fall back. */
private class FlyingGrains(val count: Int, seed: Int) {
  private val random = Random(seed)
  private val home = FloatArray(count) { (it + random.nextFloat()) / count }
  private val push = FloatArray(count) { 0.25f + 0.75f * random.nextFloat().pow(2) }
  private val side = FloatArray(count) { random.nextFloat() - 0.5f }
  val points = FloatArray(count * 2)

  /** [swing] is the height of a full hill. A full vibration throws the quickest grains about as high. */
  inline fun place(width: Float, swing: Float, motion: SandMotion, ground: (sample: Int) -> Float) {
    for (i in 0 until count) {
      val sample = (home[i] * (SAMPLES - 1)).toInt()
      val seconds = motion.ago[sample]
      val speed = 5.4f * motion.force[sample] * push[i]
      val isInTheAir = seconds < 2f * speed / GRAVITY
      points[i * 2] = if (isInTheAir) home[i] * width + side[i] * seconds * swing * 0.5f else 0f
      points[i * 2 + 1] = if (isInTheAir) ground(sample) - (speed - GRAVITY / 2f * seconds) * seconds * swing else HIDDEN
    }
  }
}

/** Where the layers lie, from the upper edge at -1 to the lower edge at 1. */
private val STRATA = floatArrayOf(-0.45f, 0.05f, 0.5f)

/** In hills per second squared. */
private const val GRAVITY = 14f

/** Far above the screen, for grains that are not in the picture. */
private const val HIDDEN = -10_000f

/** Specks for a ground, light and dark, faint enough to read text on. */
internal val groundSpecks: List<GrainTone> = listOf(
  GrainTone(Color.White.copy(alpha = 0.1f), 0.24f),
  GrainTone(Color.Black.copy(alpha = 0.05f), 0.24f),
)
