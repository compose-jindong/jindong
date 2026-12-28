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
package io.github.compose.jindong.sample.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.MotionDurationScale
import io.github.compose.jindong.core.model.HapticPattern
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Follows a pattern on screen while the device plays it. Read [positionMs] only while drawing. */
@Stable
class Playhead internal constructor(private val scope: CoroutineScope) {
  /** Position in the pattern that plays, or where the last one ended. */
  var positionMs by mutableFloatStateOf(0f)
    private set

  var isPlaying by mutableStateOf(false)
    private set

  /** False if the user turned off animations. The playhead still moves, but nothing shakes. */
  internal val shakes: Boolean get() = scope.coroutineContext[MotionDurationScale]?.scaleFactor != 0f

  private var job: Job? = null

  fun play(pattern: HapticPattern, endMs: Long = pattern.durationMs) {
    job?.cancel()
    job = scope.launch {
      positionMs = 0f
      isPlaying = true
      try {
        val start = withFrameMillis { it }
        val loopStart = pattern.loopStartMs
        while (true) {
          val elapsed = withFrameMillis { it - start }
          if (elapsed >= endMs && loopStart == null) {
            positionMs = endMs.toFloat()
            break
          }
          positionMs =
            if (loopStart == null || elapsed < loopStart) {
              elapsed.toFloat()
            } else {
              (loopStart + (elapsed - loopStart) % (pattern.durationMs - loopStart)).toFloat()
            }
        }
      } finally {
        isPlaying = false
      }
    }
  }

  fun stop() {
    job?.cancel()
  }
}

@Composable
fun rememberPlayhead(): Playhead {
  val scope = rememberCoroutineScope()
  return remember(scope) { Playhead(scope) }
}
