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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import io.github.compose.jindong.core.InternalJindongApi
import io.github.compose.jindong.core.executor.HapticExecutor
import io.github.compose.jindong.core.executor.HapticSettings
import io.github.compose.jindong.core.executor.HapticUsage
import io.github.compose.jindong.core.executor.SettingsHapticExecutor
import io.github.compose.jindong.core.executor.createHapticExecutor
import io.github.compose.jindong.executor.LocalHapticExecutor
import io.github.compose.jindong.executor.LocalHapticExecutorOverride
import io.github.compose.jindong.executor.LocalHapticSettings

/**
 * Provides [HapticExecutor] to the composition tree.
 *
 * Wrap your app content with this provider to enable haptic feedback.
 * The platform-specific context is automatically obtained:
 * - Android: Uses `LocalContext.current`
 * - iOS: No context needed
 *
 * Example:
 * ```
 * @Composable
 * fun App() {
 *     JindongProvider {
 *         // Your app content
 *         Jindong(trigger) {
 *             Haptic(100.ms)
 *         }
 *     }
 * }
 * ```
 *
 * @param usage What the haptics are for on Android. It has no effect on iOS. Changing it replaces the
 *   executor, which stops a haptic in progress. It does not replay patterns.
 * [enabled] and [intensityScale] apply to every [Jindong] inside. Changing them neither replays a
 * pattern nor recreates the executor. Jindong does not store them; keep them in your app's settings.
 *
 * @param enabled Whether patterns vibrate. Changing it to false stops the current playback, which
 *   still ends at the pattern's logical duration
 * @param intensityScale Multiplier in 0..1 for the intensity of every pattern, where 0 is silent.
 *   A change applies from the next playback
 * @param content The content to provide the executor to
 * @throws IllegalArgumentException if [intensityScale] is NaN or outside 0..1
 */
@Composable
fun JindongProvider(
  usage: HapticUsage = HapticUsage.Touch,
  enabled: Boolean = true,
  intensityScale: Float = 1f,
  content: @Composable () -> Unit,
) {
  val context = platformContext()
  val executor = LocalHapticExecutorOverride.current
    ?: remember(context, usage) { createHapticExecutor(context, usage) }

  ProvideHapticExecutor(executor, enabled, intensityScale, content)
}

@OptIn(InternalJindongApi::class)
@Composable
internal fun ProvideHapticExecutor(
  executor: HapticExecutor,
  enabled: Boolean = true,
  intensityScale: Float = 1f,
  content: @Composable () -> Unit,
) {
  val settings = HapticSettings(enabled, intensityScale)
  val adjusted = remember(executor) { SettingsHapticExecutor(executor, settings) }

  // Not a SideEffect: those run after the LaunchedEffects of the same composition have started, so a
  // key that changes together with a setting could still play with the old one.
  DisposableEffect(adjusted, settings) {
    adjusted.settings = settings
    onDispose { }
  }
  DisposableEffect(adjusted) {
    onDispose {
      runCatching { adjusted.release() }
    }
  }

  CompositionLocalProvider(
    LocalHapticExecutor provides adjusted,
    LocalHapticSettings provides settings,
  ) {
    content()
  }
}
