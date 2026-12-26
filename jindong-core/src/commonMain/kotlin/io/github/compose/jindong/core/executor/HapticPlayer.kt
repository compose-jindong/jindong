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

/**
 * Plays one continuous vibration whose intensity and sharpness follow live input such as a drag.
 *
 * ```kotlin
 * player.start(intensity = 0.2f)
 * player.update(intensity = pull, sharpness = 0.5f)
 * player.stop()
 * ```
 *
 * Intensity and sharpness are clamped to `0..1`. A call that passes NaN is ignored as a whole.
 * Intensity `0` is silent but keeps the player active.
 *
 * **Safety limit**: the vibration ends by itself 10 seconds after the last [start] or [update]. A
 * finger that is held still sends no pointer events, so to keep vibrating for longer than that, call
 * [update] again with the same values, for example once per second. Repeating the same values does
 * not restart the vibration. After the limit, only [start] vibrates again.
 *
 * **Shared motor**: a player and the patterns of the same [HapticExecutor] replace each other. The
 * newest one plays, and stopping an older one never stops it.
 *
 * **Platforms**: iOS changes the running vibration, and one [start] plays for at most 10 minutes.
 * Android cannot change a running effect, so the player replaces it at most 20 times per second and
 * skips amplitude changes below 5% of the playing amplitude, including the last one before the values
 * settle. Android ignores sharpness. Without amplitude control every
 * intensity above `0` plays at full strength. How the replacements feel has not been tested on
 * physical Android devices.
 *
 * No function throws when playback fails: the player becomes, or stays, inactive and [failure] keeps
 * the cause. All functions can be called from any thread.
 */
@ExperimentalJindongApi
public interface HapticPlayer {
  /**
   * Whether the player owns the current playback, including while intensity is `0`. This is not
   * snapshot state, so reading it does not recompose a composable when it changes.
   */
  public val isActive: Boolean

  /**
   * Native start, update, playback, or stop failure of the latest [start], for example a missing
   * `VIBRATE` permission on Android. It is kept after [stop] and is null on success, when haptics are
   * unavailable, and when another playback replaced this one.
   */
  public val failure: Throwable?
    get() = null

  /**
   * Starts vibrating and replaces the current playback. If this player is already active, the
   * vibration restarts; use [update] to change it instead.
   *
   * Does nothing if haptics are unavailable or the executor has been released.
   */
  public fun start(intensity: Float, sharpness: Float = 0.5f)

  /**
   * Changes the running vibration, or does nothing if the player is not active.
   *
   * This only stores the values and returns, so it is safe to call for every pointer event. If calls
   * arrive faster than the platform accepts them, intermediate values are dropped and the latest one
   * is used.
   */
  public fun update(intensity: Float, sharpness: Float)

  /** Stops the vibration, or does nothing if the player is not active. */
  public fun stop()
}
