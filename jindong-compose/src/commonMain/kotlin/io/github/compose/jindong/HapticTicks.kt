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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.currentCompositionLocalContext
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import io.github.compose.jindong.core.model.HapticIntensity
import io.github.compose.jindong.dsl.Transient
import io.github.compose.jindong.executor.LocalHapticExecutor
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filter
import kotlin.coroutines.cancellation.CancellationException

/**
 * Plays a tick each time [value] reaches or passes a multiple of [step], in either direction.
 *
 * Use it for slider notches, dials, pickers, and scroll snapping:
 *
 * ```
 * HapticTicks(value = { sliderValue }, step = 0.1f)
 *
 * HapticTicks(value = { angle }, step = 15f) {
 *     Transient(HapticIntensity.STRONG)
 * }
 * ```
 *
 * - The first value sets the position and does not play. So does the first value after [step] changes.
 * - Moving between two multiples, or away from one, does not play.
 * - A change that jumps over several multiples plays one tick.
 * - A value within about 1% of a step from a multiple counts as being on it, so floating-point noise
 *   neither hides a tick nor repeats it.
 * - Non-finite values are ignored.
 * - A new tick replaces one that is still playing.
 *
 * [content] is compiled on every tick and uses the values it reads at that moment. Changing
 * [content] alone does not play.
 *
 * @param value Reads the current value from snapshot state. It runs outside composition, so a change
 *   does not recompose the caller.
 * @param step Distance between ticks, which must be positive and finite
 * @param content DSL block defining one tick
 */
@Composable
fun HapticTicks(
  value: () -> Float,
  step: Float,
  content: @Composable JindongScope.() -> Unit = { Transient(HapticIntensity.MEDIUM, sharpness = 0.8f) },
) {
  val tracker = remember(step) { HapticStepTracker(step) }
  val executor = LocalHapticExecutor.current
  val currentValue by rememberUpdatedState(value)
  val currentContent by rememberUpdatedState(content)
  val currentLocals by rememberUpdatedState(currentCompositionLocalContext)

  LaunchedEffect(tracker, executor) {
    snapshotFlow { currentValue() }
      // Filter first: a change that does not tick must not cancel the tick being played.
      .filter { tracker.moveTo(it) }
      .collectLatest {
        val pattern = compilePattern(currentLocals, currentContent)
        try {
          executor.execute(pattern)
        } catch (cancellation: CancellationException) {
          throw cancellation
        } catch (_: Exception) {
          // Missing feedback must not crash the UI. HapticHandle.failure reports the cause.
        }
      }
  }
}
