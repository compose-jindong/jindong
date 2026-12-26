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
package io.github.compose.jindong

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import io.github.compose.jindong.core.InternalJindongApi
import io.github.compose.jindong.core.executor.HapticPlaybackDiagnostics
import io.github.compose.jindong.core.executor.SettingsHapticExecutor
import io.github.compose.jindong.core.model.HapticPattern
import io.github.compose.jindong.executor.LocalHapticExecutor
import io.github.compose.jindong.executor.LocalHapticSettings

/**
 * Reads the active provider's playback plan without starting [pattern]. The plan includes the
 * provider's intensity scale and is silent while the provider is disabled.
 */
@OptIn(InternalJindongApi::class)
@Composable
public fun rememberHapticPlaybackDiagnostics(pattern: HapticPattern): HapticPlaybackDiagnostics {
  val executor = LocalHapticExecutor.current
  val settings = LocalHapticSettings.current
  return remember(executor, pattern, settings) {
    // The executor receives new settings only after this composition is applied.
    if (executor is SettingsHapticExecutor) executor.diagnose(pattern, settings) else executor.diagnose(pattern)
  }
}
