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
package io.github.compose.jindong.core.fake

import io.github.compose.jindong.core.executor.HapticExecutor
import io.github.compose.jindong.core.executor.HapticPlaybackDiagnostics
import io.github.compose.jindong.core.executor.NativePlayback
import io.github.compose.jindong.core.executor.PlaybackSessions
import io.github.compose.jindong.core.model.HapticPattern
import kotlin.time.TimeSource

/** Runs the platform executors' session logic over a motor that only remembers whether it is on. */
internal class MotorHapticExecutor(timeSource: TimeSource = TimeSource.Monotonic) : HapticExecutor {
  private val sessions = PlaybackSessions(timeSource)
  val played = mutableListOf<HapticPattern>()
  val diagnosed = mutableListOf<HapticPattern>()
  var isVibrating = false
    private set
  var releases = 0
    private set

  override val isSupported = true

  override fun diagnose(pattern: HapticPattern): HapticPlaybackDiagnostics {
    diagnosed += pattern
    return super.diagnose(pattern)
  }

  override suspend fun execute(pattern: HapticPattern) = executeAsync(pattern).awaitCompletion()

  override fun executeAsync(pattern: HapticPattern): PlaybackSessions.Session = sessions.start {
    played += pattern
    isVibrating = true
    NativePlayback(pattern.durationMs) { isVibrating = false }
  }

  override fun release() = sessions.release { releases++ }
}
