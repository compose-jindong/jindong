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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.compose.jindong.core.model.HapticPattern
import io.github.compose.jindong.sample.theme.JindongTheme
import kotlin.math.PI
import kotlin.math.sin

/**
 * A pattern drawn as a string over time. Each vibration is a block: its width is the duration and its
 * height is the intensity. The string swings inside the blocks and lies flat in the pauses.
 *
 * @param expected intensities to compare with the blocks, drawn as a line across each block
 */
@Composable
fun Trace(
  pattern: HapticPattern,
  windowMs: Long,
  modifier: Modifier = Modifier,
  playhead: Playhead? = null,
  height: Dp = 188.dp,
  expected: List<Float> = emptyList(),
) {
  val colors = JindongTheme.colors
  val bars = remember(pattern, windowMs) { TimelineMapper.toBars(pattern, windowMs) }
  Column(modifier.fillMaxWidth()) {
    Canvas(
      Modifier
        .fillMaxWidth()
        .height(height)
        .then(if (playhead == null) Modifier else Modifier.shake(playhead, bars, windowMs))
        .semantics { contentDescription = describe(pattern) },
    ) {
      val position = playhead?.takeIf { it.isPlaying }?.let { it.positionMs / windowMs }
      drawTicks(windowMs, colors.line)
      drawBlocks(bars, position, colors.signal)
      drawExpected(bars, expected, colors.ink)
      drawString(bars, position, playhead?.positionMs ?: 0f, colors.ink, 2.5.dp.toPx())
      if (position != null) drawCircle(colors.ink, 5.dp.toPx(), Offset(position * size.width, size.height))
    }
    Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
      Text("0", style = JindongTheme.typography.caption, color = colors.inkSoft)
      Text("$windowMs ms", style = JindongTheme.typography.caption, color = colors.inkSoft)
    }
  }
}

/** The same drawing without an axis, small enough for a list row. */
@Composable
fun MiniTrace(pattern: HapticPattern, windowMs: Long, modifier: Modifier = Modifier) {
  val colors = JindongTheme.colors
  val bars = remember(pattern, windowMs) { TimelineMapper.toBars(pattern, windowMs) }
  Canvas(modifier) {
    drawBlocks(bars, null, colors.signal)
    drawString(bars, null, 0f, colors.ink, 1.5.dp.toPx())
  }
}

private fun describe(pattern: HapticPattern): String {
  val count = pattern.events.count { it.intensity.value > 0f || it.intensityCurve != null }
  val length = if (pattern.loopStartMs != null) "endless" else "${pattern.durationMs} milliseconds"
  return "Pattern with $count vibrations, $length"
}

private fun DrawScope.drawTicks(windowMs: Long, color: Color) {
  val step = if (windowMs > 1600L) 500L else 100L
  for (ms in 0L..windowMs step step) {
    val x = ms.toFloat() / windowMs * size.width
    drawLine(color, Offset(x, size.height - 6.dp.toPx()), Offset(x, size.height), 1.dp.toPx())
  }
}

private fun DrawScope.drawBlocks(bars: List<TimelineBar>, position: Float?, color: Color) {
  val middle = size.height / 2f
  bars.forEach { bar ->
    if (bar.heightFraction == 0f && bar.endHeightFraction == 0f) return@forEach
    val left = bar.leftFraction * size.width
    val width = maxOf(3.dp.toPx(), bar.widthFraction * size.width)
    val start = bar.heightFraction * middle
    val end = bar.endHeightFraction * middle
    val tone = if (position == null || position >= bar.leftFraction) color else color.copy(alpha = 0.35f)
    if (start == end) {
      val radius = minOf(4.dp.toPx(), width / 2f)
      drawRoundRect(tone, Offset(left, middle - start), Size(width, start * 2f), CornerRadius(radius))
    } else {
      val slope = Path().apply {
        moveTo(left, middle - start)
        lineTo(left + width, middle - end)
        lineTo(left + width, middle + end)
        lineTo(left, middle + start)
        close()
      }
      drawPath(slope, tone)
    }
  }
}

private fun DrawScope.drawExpected(bars: List<TimelineBar>, expected: List<Float>, color: Color) {
  val overhang = 4.dp.toPx()
  bars.zip(expected).forEach { (bar, intensity) ->
    val y = size.height / 2f * (1f - intensity * FULL_HEIGHT)
    val left = bar.leftFraction * size.width
    drawLine(color, Offset(left - overhang, y), Offset(left + bar.widthFraction * size.width + overhang, y), 2.dp.toPx())
  }
}

private fun DrawScope.drawString(
  bars: List<TimelineBar>,
  position: Float?,
  positionMs: Float,
  color: Color,
  strokeWidth: Float,
) {
  val middle = size.height / 2f
  val step = 1.dp.toPx()
  val string = Path().apply { moveTo(0f, middle) }
  bars.sortedBy { it.leftFraction }.forEach { bar ->
    val left = bar.leftFraction * size.width
    val width = maxOf(3.dp.toPx(), bar.widthFraction * size.width)
    val isSounding = position != null && position >= bar.leftFraction && position < bar.leftFraction + bar.widthFraction
    val phase = if (isSounding) positionMs * 0.09f else 0f
    val waves = maxOf(1f, (width / 9.dp.toPx()).toInt().toFloat())
    string.lineTo(left, middle)
    var x = 0f
    while (x < width) {
      val inner = x / width
      val level = bar.heightFraction + (bar.endHeightFraction - bar.heightFraction) * inner
      val edge = minOf(1f, inner * waves * 5f, (1f - inner) * waves * 5f)
      string.lineTo(left + x, middle - sin(inner * waves * 2f * PI.toFloat() - phase) * level * edge * middle * 0.86f)
      x += step
    }
    string.lineTo(left + width, middle)
  }
  string.lineTo(size.width, middle)
  drawPath(string, color, style = Stroke(strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round))
}
