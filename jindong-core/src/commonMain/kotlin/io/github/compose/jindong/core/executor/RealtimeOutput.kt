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

import kotlin.time.Duration

/** Native side of one realtime playback. It is only used while the [PlaybackSessions] lock is held. */
internal interface RealtimeOutput {
  val playback: NativePlayback

  /** Pause after the start and after each native change. Updates that arrive meanwhile are conflated. */
  val minUpdateInterval: Duration

  /** Time until [update] must run again even if the target does not change. */
  val refreshIn: Duration get() = Duration.INFINITE

  /**
   * Applies [target] and returns whether it changed the native playback. Throws if playback fails, or
   * [kotlin.coroutines.cancellation.CancellationException] if a newer playback owns the motor.
   */
  fun update(target: RealtimeTarget): Boolean
}
