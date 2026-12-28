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
package io.github.compose.jindong.sample.intro

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import io.github.compose.jindong.sample.Res
import io.github.compose.jindong.sample.logo
import io.github.compose.jindong.sample.pattern.recipes
import io.github.compose.jindong.sample.pattern.toPattern
import io.github.compose.jindong.sample.sand.Dunes
import io.github.compose.jindong.sample.sand.RESTING
import io.github.compose.jindong.sample.sand.SAMPLES
import io.github.compose.jindong.sample.sand.lay
import io.github.compose.jindong.sample.sand.soften
import io.github.compose.jindong.sample.sand.weigh
import io.github.compose.jindong.sample.theme.JindongColors
import io.github.compose.jindong.sample.theme.JindongTheme
import org.jetbrains.compose.resources.imageResource
import kotlin.math.roundToInt

/** Where the first screen draws its wave: the [bounds] of the stage in the window, and its quiet line. */
@Immutable
data class FirstWave(val bounds: Rect, val baseline: Float)

/** Size of the logo on the launch screens of both platforms. */
private val LOGO_SIZE = 160.dp

private const val OPENING_MS = 720
private const val FADE_MS = 130

/** How far the picture goes on beyond the logo on each side, on the grid of the logo. */
private const val PICTURE_MARGIN = 160f

/** The part of the opening after which the grains of the picture have given way to plain shapes. */
private const val STILL = 0.3f

/** The logo has its full size after this part of the opening, and its wave starts to change after that one. */
private const val GROWN = 0.62f
private const val CHANGES = 0.36f

/** From here on, the first screen shows through. Its wave lies on this one by then. */
private const val LEAVES = 0.82f

/**
 * Takes over from the launch screen, which shows the same logo at the same place, and opens the logo until
 * its two grounds are the grounds of the app and its wave is the first wave. The app is already drawn
 * behind it, so nothing waits for this.
 *
 * @param canStart false while the launch screen still covers the window
 * @param first null if the app opened on another screen or motion is reduced. The logo then fades away in its place
 * @param corner radius of the logo on the launch screen, as a part of its size
 */
@Composable
internal fun LogoIntro(canStart: Boolean, first: FirstWave?, corner: Float, onDone: () -> Unit) {
  val colors = JindongTheme.colors
  val picture = imageResource(Res.drawable.logo)
  val time = remember { Animatable(0f) }
  val scene = remember { LogoScene() }
  val done by rememberUpdatedState(onDone)
  val target by rememberUpdatedState(first)
  LaunchedEffect(canStart) {
    if (!canStart) return@LaunchedEffect
    // The first layout reports the wave.
    withFrameNanos { }
    time.animateTo(1f, tween(if (target != null) OPENING_MS else FADE_MS, easing = LinearEasing))
    done()
  }
  Canvas(
    Modifier.fillMaxSize().graphicsLayer {
      val leaves = if (first != null) LEAVES else 0f
      alpha = 1f - ((time.value - leaves) / (1f - leaves)).coerceAtLeast(0f)
    },
  ) { with(scene) { draw(if (first != null) time.value else 0f, first, corner, picture, colors) } }
}

private class LogoScene {
  private val dunes = Dunes(recipes.first().score.toPattern())
  private val middle = FloatArray(SAMPLES)
  private val half = FloatArray(SAMPLES)

  // The wave of the logo goes on to both sides of its picture, so there are points beyond the window.
  private val x = FloatArray(SAMPLES + 2 * BEYOND)
  private val y = FloatArray(x.size)
  private val reach = FloatArray(x.size)
  private val logoX = FloatArray(x.size) { logoAt((it - BEYOND) / (SAMPLES - 1f)) }
  private val mask = Path()
  private val ground = Path()
  private val band = Path()

  fun DrawScope.draw(time: Float, first: FirstWave?, corner: Float, picture: ImageBitmap, colors: JindongColors) {
    val grown = ease.transform((time / GROWN).coerceAtMost(1f))
    val changed = change.transform(((time - CHANGES) / (1f - CHANGES)).coerceAtLeast(0f))
    val stage = first?.bounds ?: Rect(Offset.Zero, size)
    val start = LOGO_SIZE.toPx()
    val logo = Rect(Offset((size.width - start) / 2f, (size.height - start) / 2f), Size(start, start))
    // Keeps its form while it opens, and ends far outside of the window.
    val open = lerp(start, 2.5f * size.maxDimension, grown * grown)
    drawRect(colors.calmUp)
    mask.rewind()
    mask.addRoundRect(RoundRect(Rect(logo.center - Offset(open / 2f, open / 2f), Size(open, open)), CornerRadius(corner * open)))
    clipPath(mask) {
      if (first != null) shapes(grown, changed, logo, first, colors)
      val still = (1f - time / STILL).coerceIn(0f, 1f)
      if (still > 0f) {
        val wide = stage.width / Logo.SIZE
        val scale = lerp(start / Logo.SIZE, wide, grown)
        val left = lerp(logo.left, stage.left, grown) - PICTURE_MARGIN * scale
        val top = lerp(logo.top, stage.top + stage.height * (first?.baseline ?: 0.5f) - Logo.HORIZON * wide, grown) - PICTURE_MARGIN * scale
        val side = ((Logo.SIZE + 2f * PICTURE_MARGIN) * scale).roundToInt()
        drawImage(
          picture,
          dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
          dstSize = IntSize(side, side),
          alpha = still,
        )
      }
    }
  }

  private fun DrawScope.shapes(grown: Float, changed: Float, logo: Rect, first: FirstWave, colors: JindongColors) {
    val stage = first.bounds
    dunes.lay(middle, stage.size, first.baseline)
    dunes.weigh(middle, half, stage.size, RESTING.toPx())
    // Without grains on it, the edge of a hill has to be smoother.
    soften(half, 6)
    val scale = logo.width / Logo.SIZE
    val wide = stage.width / Logo.SIZE
    val lift = stage.top + stage.height * first.baseline - Logo.HORIZON * wide
    for (i in x.indices) {
      val sample = (i - BEYOND).coerceIn(0, SAMPLES - 1)
      val fraction = (i - BEYOND) / (SAMPLES - 1f)
      val at = logoX[i]
      // First the logo grows as it is. Then its bends move on and become the hills.
      x[i] = lerp(lerp(logo.left + at * scale, stage.left + at * wide, grown), stage.left + stage.width * fraction, changed)
      y[i] = lerp(lerp(logo.top + Logo.center(at) * scale, lift + Logo.center(at) * wide, grown), stage.top + middle[sample], changed)
      reach[i] = lerp(Logo.thickness(at) * lerp(scale, wide, grown) / 2f, half[sample], changed)
    }
    val last = x.lastIndex
    // At night the picture has the colors of the app already.
    val isNight = colors.calmUp.luminance() < 0.5f
    val logoGround = if (isNight) colors.down else logoDown
    ground.rewind()
    ground.moveTo(-size.width, y[0])
    for (i in 0..last) ground.lineTo(x[i], y[i])
    ground.lineTo(2f * size.width, y[last])
    ground.lineTo(2f * size.width, size.height + 1f)
    ground.lineTo(-size.width, size.height + 1f)
    ground.close()
    band.rewind()
    band.moveTo(-size.width, y[0] - reach[0])
    for (i in 0..last) band.lineTo(x[i], y[i] - reach[i])
    for (i in last downTo 0) band.lineTo(x[i], y[i] + reach[i])
    band.lineTo(-size.width, y[0] + reach[0])
    band.close()

    drawRect(lerp(if (isNight) colors.calmUp else logoUp, colors.calmUp, grown))
    val horizon = lerp(logo.center.y, stage.top + stage.height * (first.baseline - 0.25f), grown)
    val calm = lerp(logo.bottom, stage.bottom, grown)
    drawPath(ground, Brush.verticalGradient(listOf(lerp(logoGround, colors.down, grown), lerp(logoGround, colors.calmDown, grown)), horizon, calm))
    drawPath(band, lerp(if (isNight) colors.wave else logoWave, colors.wave, grown))
  }

  /**
   * The place in the logo that turns into the place at [fraction] of the first wave. The crests of the logo
   * become the two hills, and its dip becomes the pause between them.
   */
  private fun logoAt(fraction: Float): Float {
    val (one, two) = dunes.hills
    val from = floatArrayOf(
      0f,
      dunes.fractionAt((one.startMs + one.endMs) / 2f),
      dunes.fractionAt((one.endMs + two.startMs) / 2f),
      dunes.fractionAt((two.startMs + two.endMs) / 2f),
      1f,
    )
    val to = floatArrayOf(-60f, Logo.FIRST_CREST, Logo.DIP, Logo.SECOND_CREST, 560f)
    if (fraction < 0f) return to.first() + fraction * SIDE
    if (fraction > 1f) return to.last() + (fraction - 1f) * SIDE
    val k = (1 until from.lastIndex).firstOrNull { fraction < from[it] } ?: from.lastIndex
    return lerp(to[k - 1], to[k], (fraction - from[k - 1]) / (from[k] - from[k - 1]))
  }

  private companion object {
    /** Points beyond each side of the window, and how much of the logo one window width of them covers. */
    const val BEYOND = 90
    const val SIDE = 900f
    val ease = CubicBezierEasing(0.35f, 0f, 0.15f, 1f)
    val change = CubicBezierEasing(0.45f, 0f, 0.15f, 1f)
    val logoUp = Color(0xFFFFE7AE)
    val logoDown = Color(0xFFCC4127)
    val logoWave = Color(0xFF230A36)
  }
}
