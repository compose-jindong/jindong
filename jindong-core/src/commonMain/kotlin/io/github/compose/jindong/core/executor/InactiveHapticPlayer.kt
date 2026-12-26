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

import io.github.compose.jindong.core.ExperimentalJindongApi

/** Player of an executor that does not support realtime playback. */
@OptIn(ExperimentalJindongApi::class)
internal object InactiveHapticPlayer : HapticPlayer {
  override val isActive: Boolean get() = false
  override fun start(intensity: Float, sharpness: Float) = Unit
  override fun update(intensity: Float, sharpness: Float) = Unit
  override fun stop() = Unit
}
