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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlin.random.Random

/** One color of grains, and the part of the surface that it covers. */
internal class GrainTone(val color: Color, val share: Float)

/**
 * A see-through layer of still grains to lay over a color. It is drawn once into a small tile, so
 * covering the whole screen costs no more than an image.
 */
@Composable
internal fun rememberGrain(tones: List<GrainTone>): ShaderBrush {
  val grain = with(LocalDensity.current) { 1.1.dp.toPx() }
  return remember(tones, grain) {
    val tile = ImageBitmap(TILE, TILE)
    val canvas = Canvas(tile)
    val random = Random(11)
    val paint = Paint().apply {
      strokeWidth = grain
      strokeCap = StrokeCap.Square
    }
    tones.forEach { tone ->
      paint.color = tone.color
      val count = (TILE * TILE / (grain * grain) * tone.share).toInt()
      canvas.drawPoints(PointMode.Points, List(count) { Offset(random.nextFloat() * TILE, random.nextFloat() * TILE) }, paint)
    }
    ShaderBrush(ImageShader(tile, TileMode.Repeated, TileMode.Repeated))
  }
}

private const val TILE = 320
