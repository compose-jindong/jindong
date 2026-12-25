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
package io.github.compose.jindong.core.model

import kotlin.time.Duration

/**
 * iOS Core Haptics parameters.
 * These parameters are ignored on Android.
 *
 * Only [sharpness] affects playback. The other properties were never read and are removed in 2.0.
 *
 * @property sharpness Sharpness of the haptic from 0.0 (dull) to 1.0 (sharp)
 * @property attackTime Has no effect
 * @property decayTime Has no effect
 * @property releaseTime Has no effect
 * @property sustained Has no effect
 */
public data class IosHapticParameters
@Deprecated(INERT_PARAMETERS_MESSAGE)
constructor(
  val sharpness: Float = 0.5f,
  @Deprecated(INERT_PARAMETERS_MESSAGE)
  val attackTime: Duration? = null,
  @Deprecated(INERT_PARAMETERS_MESSAGE)
  val decayTime: Duration? = null,
  @Deprecated(INERT_PARAMETERS_MESSAGE)
  val releaseTime: Duration? = null,
  @Deprecated(INERT_PARAMETERS_MESSAGE)
  val sustained: Boolean? = null,
) {
  @Suppress("DEPRECATION")
  public constructor(sharpness: Float) : this(sharpness, null, null, null, null)
}

private const val INERT_PARAMETERS_MESSAGE =
  "Only sharpness affects playback. The other parameters are removed in 2.0; pass sharpness alone."
