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

import io.github.compose.jindong.core.HapticPresets
import io.github.compose.jindong.core.dsl.buildHapticPattern
import io.github.compose.jindong.core.dsl.hapticCurve
import io.github.compose.jindong.core.model.HapticIntensity
import io.github.compose.jindong.core.model.HapticPattern
import io.github.compose.jindong.core.ms

internal val correctFeedback: HapticPattern = buildHapticPattern {
  repeat(3) {
    transient(HapticIntensity.STRONG, sharpness = 0.9f)
    delay(80.ms)
  }
}

internal val celebrationFeedback: HapticPattern = buildHapticPattern {
  include(correctFeedback)
  continuous(
    300.ms,
    intensityCurve = hapticCurve {
      point(0.ms, 0f)
      point(80.ms, 0.8f)
      point(300.ms, 0f)
    },
    sharpnessCurve = hapticCurve {
      point(0.ms, 0.2f)
      point(300.ms, 0.8f)
    },
  )
}

internal val errorFeedback: HapticPattern = buildHapticPattern {
  parallel {
    continuous(
      300.ms,
      sharpness = 0.2f,
      intensityCurve = hapticCurve {
        point(0.ms, 0.7f)
        point(120.ms, 0.3f)
        point(300.ms, 0f)
      },
    )
    transient(HapticIntensity.HIGH, sharpness = 0.9f)
  }
  delay(100.ms)
}

internal data class FeedbackPreset(val name: String, val pattern: HapticPattern)

internal val richFeedbackPresets: List<FeedbackPreset> = listOf(
  FeedbackPreset("Correct", correctFeedback),
  FeedbackPreset("Celebration", celebrationFeedback),
  FeedbackPreset("Error", errorFeedback),
)

internal val semanticPresets: List<FeedbackPreset> = listOf(
  FeedbackPreset("Success", HapticPresets.Success),
  FeedbackPreset("Warning", HapticPresets.Warning),
  FeedbackPreset("Error", HapticPresets.Error),
  FeedbackPreset("Selection", HapticPresets.Selection),
  FeedbackPreset("Light impact", HapticPresets.LightImpact),
  FeedbackPreset("Heavy impact", HapticPresets.HeavyImpact),
)

/** Patterns built only from vibrations and pauses. */
internal val basicPresets: List<FeedbackPreset> = listOf(
  FeedbackPreset(
    "Single tap",
    buildHapticPattern {
      haptic(50.ms, HapticIntensity.Custom(0.6f))
      delay(150.ms)
    },
  ),
  FeedbackPreset(
    "Double tap",
    buildHapticPattern {
      haptic(40.ms, HapticIntensity.Custom(0.6f))
      delay(90.ms)
      haptic(40.ms, HapticIntensity.Custom(0.6f))
      delay(130.ms)
    },
  ),
  FeedbackPreset(
    "Triple tap",
    buildHapticPattern {
      haptic(40.ms, HapticIntensity.Custom(0.6f))
      delay(90.ms)
      haptic(40.ms, HapticIntensity.Custom(0.6f))
      delay(90.ms)
      haptic(40.ms, HapticIntensity.Custom(0.6f))
      delay(120.ms)
    },
  ),
  FeedbackPreset(
    "Light feedback",
    buildHapticPattern {
      haptic(40.ms, HapticIntensity.Custom(0.25f))
      delay(120.ms)
    },
  ),
  FeedbackPreset(
    "Strong feedback",
    buildHapticPattern {
      haptic(80.ms, HapticIntensity.Custom(0.75f))
      delay(120.ms)
    },
  ),
  FeedbackPreset(
    "Heartbeat",
    buildHapticPattern {
      haptic(60.ms, HapticIntensity.Custom(0.9f))
      delay(50.ms)
      haptic(50.ms, HapticIntensity.Custom(0.4f))
      delay(320.ms)
      haptic(60.ms, HapticIntensity.Custom(0.9f))
      delay(50.ms)
      haptic(50.ms, HapticIntensity.Custom(0.4f))
      delay(260.ms)
    },
  ),
  FeedbackPreset(
    "Notification",
    buildHapticPattern {
      haptic(50.ms, HapticIntensity.Custom(0.4f))
      delay(110.ms)
      haptic(60.ms, HapticIntensity.Custom(0.8f))
      delay(120.ms)
    },
  ),
  FeedbackPreset(
    "Rising success",
    buildHapticPattern {
      haptic(50.ms, HapticIntensity.Custom(0.3f))
      delay(100.ms)
      haptic(50.ms, HapticIntensity.Custom(0.55f))
      delay(100.ms)
      haptic(60.ms, HapticIntensity.Custom(0.8f))
      delay(100.ms)
    },
  ),
  FeedbackPreset(
    "Urgent error",
    buildHapticPattern {
      haptic(60.ms, HapticIntensity.Custom(1.0f))
      delay(60.ms)
      haptic(60.ms, HapticIntensity.Custom(1.0f))
      delay(60.ms)
      haptic(60.ms, HapticIntensity.Custom(1.0f))
      delay(60.ms)
    },
  ),
  FeedbackPreset(
    "Ramp up",
    buildHapticPattern {
      haptic(50.ms, HapticIntensity.Custom(0.25f))
      delay(90.ms)
      haptic(50.ms, HapticIntensity.Custom(0.5f))
      delay(90.ms)
      haptic(50.ms, HapticIntensity.Custom(0.75f))
      delay(90.ms)
      haptic(60.ms, HapticIntensity.Custom(1.0f))
      delay(80.ms)
    },
  ),
)

internal val presetGroups: List<Pair<String, List<FeedbackPreset>>> = listOf(
  "Built into Jindong" to semanticPresets,
  "Shaped with curves" to richFeedbackPresets,
  "Built from taps and pauses" to basicPresets,
)
