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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import io.github.compose.jindong.core.ExperimentalJindongApi
import io.github.compose.jindong.core.executor.HapticPlayer
import io.github.compose.jindong.executor.LocalHapticExecutor

/**
 * Remembers a [HapticPlayer] for a vibration that follows a gesture. Must be called inside a
 * `JindongProvider { }` scope.
 *
 * Leaving composition stops the vibration, and the player does nothing from then on. The player is
 * replaced if the provider's executor changes, so use it as a key for a long-lived gesture handler.
 *
 * ```
 * val player = rememberHapticPlayer()
 *
 * Modifier.pointerInput(player) {
 *     detectVerticalDragGestures(
 *         onDragStart = { player.start(intensity = 0.2f) },
 *         onDragEnd = player::stop,
 *         onDragCancel = player::stop,
 *     ) { change, _ ->
 *         player.update(intensity = change.position.y / size.height, sharpness = 0.5f)
 *     }
 * }
 * ```
 */
@ExperimentalJindongApi
@Composable
public fun rememberHapticPlayer(): HapticPlayer {
  val executor = LocalHapticExecutor.current
  val player = remember(executor) { ComposedHapticPlayer(executor.createPlayer()) }
  DisposableEffect(player) {
    onDispose { player.dispose() }
  }
  return player
}

/** Ignores a [start] that arrives after leaving composition, when nothing would stop it any more. */
@OptIn(ExperimentalJindongApi::class)
private class ComposedHapticPlayer(private val player: HapticPlayer) : HapticPlayer by player {
  private var disposed = false

  override fun start(intensity: Float, sharpness: Float) {
    if (!disposed) player.start(intensity, sharpness)
  }

  fun dispose() {
    disposed = true
    runCatching { player.stop() }
  }
}
