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
package io.github.compose.jindong.sample.android

import android.animation.ValueAnimator
import android.os.Build
import android.view.View
import android.view.animation.PathInterpolator
import android.window.SplashScreenView
import androidx.annotation.RequiresApi
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.core.animation.doOnEnd
import kotlin.math.roundToInt

/** Sizes in `splash_wave.xml`, in dp: the whole icon, and the wave in its middle. */
private const val ICON = 288f
private val waveInIcon = Size(160f, 95.8f)

private const val MOVE_MS = 420L

/** The part of the time after which the two waves lie on each other, and the first one can fade. */
private const val ARRIVED = 0.75f

/**
 * Moves the wave of the splash screen onto the [wave] of the first screen while the ground around it
 * fades into that screen. The app already runs behind it, so nothing waits for this. Without a wave to
 * go to, the splash screen only fades.
 */
@RequiresApi(Build.VERSION_CODES.S)
internal fun SplashScreenView.turnInto(wave: Rect?) {
  if (!ValueAnimator.areAnimatorsEnabled()) {
    remove()
    return
  }
  val ground = background
  // Drawn again at each size, because a stretched icon view would be blurred.
  val flying = if (wave == null) null else context.getDrawable(R.drawable.splash_wave)?.mutate()
  if (flying != null) {
    iconView?.visibility = View.INVISIBLE
    overlay.add(flying)
  }
  val density = resources.displayMetrics.density
  val start = Rect(Offset((width - waveInIcon.width * density) / 2f, (height - waveInIcon.height * density) / 2f), waveInIcon * density)
  val ease = PathInterpolator(0.3f, 0f, 0.1f, 1f)
  ValueAnimator.ofFloat(0f, 1f).apply {
    duration = MOVE_MS
    addUpdateListener {
      val part = it.animatedFraction
      val moved = (part / ARRIVED).coerceAtMost(1f)
      val fade = 1f - moved
      ground?.alpha = (255 * fade).roundToInt()
      if (flying == null || wave == null) {
        alpha = fade
      } else {
        val at = lerp(start, wave, ease.getInterpolation(moved))
        val halfWidth = at.width * ICON / waveInIcon.width / 2f
        val halfHeight = at.height * ICON / waveInIcon.height / 2f
        flying.setBounds(
          (at.center.x - halfWidth).roundToInt(),
          (at.center.y - halfHeight).roundToInt(),
          (at.center.x + halfWidth).roundToInt(),
          (at.center.y + halfHeight).roundToInt(),
        )
        flying.alpha = (255 * ((1f - part) / (1f - ARRIVED)).coerceAtMost(1f)).roundToInt()
      }
    }
    doOnEnd { remove() }
    start()
  }
}
