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
package io.github.compose.jindong.sample.editor

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import io.github.compose.jindong.core.HapticPresets
import io.github.compose.jindong.core.dsl.buildHapticPattern
import io.github.compose.jindong.core.executor.HapticExecutor
import io.github.compose.jindong.core.executor.HapticHandle
import io.github.compose.jindong.core.model.HapticIntensity
import io.github.compose.jindong.core.model.HapticPattern
import io.github.compose.jindong.core.ms
import io.github.compose.jindong.rememberHapticExecutor
import io.github.compose.jindong.sample.components.Playhead
import io.github.compose.jindong.sample.components.rememberPlayhead
import io.github.compose.jindong.sample.pattern.Knob
import io.github.compose.jindong.sample.pattern.KnobKind

/**
 * Plays patterns on the device and moves the picture along with them. Most apps only need `Jindong(key) { }`.
 * This screen starts a pattern at the moment the finger lands, and its picture has to know the position.
 */
@Stable
class Feel internal constructor(private val executor: HapticExecutor, val playhead: Playhead) {
  private var handle: HapticHandle? = null

  fun play(pattern: HapticPattern) {
    // The device first: it takes a few milliseconds to start, and the picture starts with the next frame.
    handle = executor.executeAsync(pattern)
    playhead.play(pattern, endMs = pattern.durationMs + IMPACT_MS)
  }

  /** Stops [pattern] if it repeats and plays now. Any other pattern starts again. */
  fun toggle(pattern: HapticPattern) = if (pattern.isEndless && playhead.isPlaying) stop() else play(pattern)

  fun stop() {
    handle?.cancel()
    playhead.stop()
  }

  /** A short answer to each step of [knob]: a strength feels as strong as it is, and any other number ticks. */
  fun notch(knob: Knob, value: Float) {
    playhead.stop()
    val answer = if (knob.kind == KnobKind.Strength) tapOf(value) else HapticPresets.Selection
    handle = executor.executeAsync(answer)
  }

  private fun tapOf(strength: Float): HapticPattern = buildHapticPattern { haptic(20.ms, HapticIntensity.Custom(strength)) }

  private companion object {
    /** An impact has no length. The picture shows the last one for this long. */
    const val IMPACT_MS = 40L
  }
}

@Composable
fun rememberFeel(): Feel {
  val executor = rememberHapticExecutor()
  val playhead = rememberPlayhead()
  val feel = remember(executor, playhead) { Feel(executor, playhead) }
  DisposableEffect(feel) { onDispose(feel::stop) }
  return feel
}
