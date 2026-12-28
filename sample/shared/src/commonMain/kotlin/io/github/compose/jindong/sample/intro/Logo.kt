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

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.tanh

/**
 * The wave of the app icon. These are the formulas that draw the logo, on its grid of 512 by 512, so the
 * wave is the same one and not a likeness. It comes in from the left and fades out on the right.
 */
internal object Logo {
  const val SIZE = 512f

  /** Height around which the wave swings. */
  const val HORIZON = 262f

  /** Places of the first crest, the dip, and the second crest. */
  const val FIRST_CREST = 70f
  const val DIP = 222f
  const val SECOND_CREST = 352.7f

  /** From here on, no wave is left on the horizon. */
  private const val END = 452f

  /** The logo ends at 0. A window that goes on further to the left sees the wave come up out of a quiet line. */
  private const val QUIET = -290f
  private const val LAST_DIP = -107f

  /** Height of the middle of the wave, which is also the horizon between the two grounds. */
  fun center(x: Float): Float {
    val n = halfPeriods(x)
    return HORIZON - smooth(QUIET, LAST_DIP, x) * 116f * 0.60f.pow(maxOf(n, -2.5f)) * tanh(cos(PI.toFloat() * n)) / tanh(1f)
  }

  fun thickness(x: Float): Float {
    val n = halfPeriods(x)
    val swell = 104f + 14f * cos(PI.toFloat() * n).pow(2)
    return smooth(QUIET, LAST_DIP, x) * swell * 0.80f.pow(maxOf(n, -0.6f)) * (1f - 0.80f * smooth(230f, 470f, x)) * (1f - smooth(400f, END, x))
  }

  /** Half periods since the first crest. Each one is a bit shorter than the one before. */
  private fun halfPeriods(x: Float): Float = -ln(maxOf(1f - (x - FIRST_CREST) * (1f - SHRINK) / FIRST_HALF_PERIOD, 1e-3f)) / ln(1f / SHRINK)

  private fun smooth(from: Float, to: Float, x: Float): Float {
    val t = ((x - from) / (to - from)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
  }

  private const val FIRST_HALF_PERIOD = 152f
  private const val SHRINK = 0.86f
}
