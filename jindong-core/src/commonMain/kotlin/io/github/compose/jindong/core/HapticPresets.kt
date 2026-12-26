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
package io.github.compose.jindong.core

import io.github.compose.jindong.core.dsl.buildHapticPattern
import io.github.compose.jindong.core.dsl.hapticCurve
import io.github.compose.jindong.core.model.HapticIntensity
import io.github.compose.jindong.core.model.HapticPattern
import kotlin.time.Duration

/**
 * Ready-made patterns for common meanings.
 *
 * Each preset is an ordinary [HapticPattern], so it can be played, placed with `clip`, and transformed:
 *
 * ```kotlin
 * HapticPresets.Success.play()
 * HapticPresets.Error.scaleIntensity(0.5f).play()
 * ```
 *
 * Presets differ in pulse count, pulse length, and rhythm as well as intensity, so they stay distinct
 * on devices without amplitude control. They are Jindong patterns and do not promise to feel the same
 * as the system effects.
 *
 * The timings and intensities are initial values that have not been tuned on physical devices. They
 * may change.
 */
public object HapticPresets {
  /** Two quick taps, the second one stronger. */
  public val Success: HapticPattern = buildHapticPattern {
    transient(HapticIntensity.MEDIUM, sharpness = 0.5f)
    delay(100.ms)
    transient(HapticIntensity.HIGH, sharpness = 0.5f)
  }

  /** Two slow, soft buzzes. */
  public val Warning: HapticPattern = buildHapticPattern {
    val buzz = hapticCurve {
      point(0.ms, 0f)
      point(30.ms, 0.75f)
      point(100.ms, 0f)
    }
    continuous(100.ms, sharpness = 0.3f, intensityCurve = buzz)
    delay(100.ms)
    continuous(100.ms, sharpness = 0.3f, intensityCurve = buzz)
  }

  /** Four rapid, strong taps. */
  public val Error: HapticPattern = buildHapticPattern {
    transient(HapticIntensity.HIGH, sharpness = 0.8f)
    repeat(3) {
      delay(70.ms)
      transient(HapticIntensity.HIGH, sharpness = 0.8f)
    }
  }

  /** One minimal tap for moving between options. */
  public val Selection: HapticPattern = buildHapticPattern {
    transient(HapticIntensity.MEDIUM, sharpness = 0.8f)
  }

  /** One short, soft hit. */
  public val LightImpact: HapticPattern = impact(25.ms, HapticIntensity.MEDIUM, HapticIntensity.LIGHT, sharpness = 0.5f)

  /** One long, strong hit. */
  public val HeavyImpact: HapticPattern = impact(60.ms, HapticIntensity.HIGH, HapticIntensity.STRONG, sharpness = 0.2f)

  // Every lone transient becomes the same pulse without amplitude control, so the body carries the weight.
  private fun impact(length: Duration, hit: HapticIntensity, body: HapticIntensity, sharpness: Float): HapticPattern = buildHapticPattern {
    parallel {
      transient(hit, sharpness)
      continuous(length, body, sharpness)
    }
  }
}
