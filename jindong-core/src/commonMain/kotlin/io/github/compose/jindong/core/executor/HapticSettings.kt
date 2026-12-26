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
package io.github.compose.jindong.core.executor

import io.github.compose.jindong.core.InternalJindongApi
import io.github.compose.jindong.core.model.HapticPattern
import io.github.compose.jindong.core.model.scaleIntensity

/** App-wide playback settings. [intensityScale] must be in 0..1. */
@InternalJindongApi
public data class HapticSettings(
  val isEnabled: Boolean = true,
  val intensityScale: Float = 1f,
) {
  init {
    require(intensityScale in 0f..1f) { "intensityScale must be in 0..1, was $intensityScale" }
  }

  internal fun scale(pattern: HapticPattern): HapticPattern = if (intensityScale == 1f) pattern else pattern.scaleIntensity(intensityScale)
}
