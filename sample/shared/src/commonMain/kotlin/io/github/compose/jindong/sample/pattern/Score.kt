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
package io.github.compose.jindong.sample.pattern

import androidx.compose.runtime.Immutable
import io.github.compose.jindong.core.dsl.HapticPatternScope
import io.github.compose.jindong.core.dsl.buildHapticPattern
import io.github.compose.jindong.core.dsl.hapticCurve
import io.github.compose.jindong.core.model.HapticIntensity
import io.github.compose.jindong.core.model.HapticPattern
import io.github.compose.jindong.core.ms

/** One line of a pattern. The app shows it as code, draws it as a hill of sand, and lets the user change it. */
@Immutable
sealed interface Step {
  /** A vibration with one strength. */
  data class Buzz(val ms: Int, val strength: Float) : Step

  /** An impact without a length. */
  data class Tap(val strength: Float, val sharpness: Float) : Step

  /** A vibration that rises to its strength at [peakMs] and dies away. */
  data class Swell(val ms: Int, val peakMs: Int, val strength: Float) : Step

  data class Pause(val ms: Int) : Step

  /** The same vibration [times] times, each one weaker by [loss]. */
  data class Fade(val times: Int, val ms: Int, val loss: Float, val pauseMs: Int) : Step

  data class Repeat(val times: Int, val steps: List<Step>) : Step

  /** Plays until it is stopped. */
  data class Forever(val steps: List<Step>) : Step
}

@Immutable
data class Score(val steps: List<Step>) {
  constructor(vararg steps: Step) : this(steps.toList())
}

/** The pattern that the device plays. */
fun Score.toPattern(): HapticPattern = buildHapticPattern { steps.forEach { add(it) } }

private fun HapticPatternScope.add(step: Step) {
  when (step) {
    is Step.Buzz -> haptic(step.ms.ms, HapticIntensity.Custom(step.strength))

    is Step.Tap -> transient(HapticIntensity.Custom(step.strength), step.sharpness)

    is Step.Swell -> continuous(
      step.ms.ms,
      intensityCurve = hapticCurve {
        point(0.ms, 0f)
        point(step.peakMs.ms, step.strength)
        point(step.ms.ms, 0f)
      },
    )

    is Step.Pause -> delay(step.ms.ms)

    is Step.Fade -> repeatWithIndex(step.times) { index ->
      haptic(step.ms.ms, HapticIntensity.Custom(1f - index * step.loss))
      delay(step.pauseMs.ms)
    }

    is Step.Repeat -> repeat(step.times) { step.steps.forEach { add(it) } }

    is Step.Forever -> repeatForever { step.steps.forEach { add(it) } }
  }
}

/** Where a step is: its index, and inside a repeat also the index of the inner step. */
typealias StepPath = List<Int>

/** The step behind each vibration of the pattern, in the order in which they play. */
fun Score.hits(): List<StepPath> = steps.flatMapIndexed { index, step -> hitsOf(step, listOf(index)) }

private fun hitsOf(step: Step, path: StepPath): List<StepPath> = when (step) {
  is Step.Pause -> emptyList()
  is Step.Fade -> List(step.times) { path }
  is Step.Repeat -> List(step.times) { inner(step.steps, path) }.flatten()
  is Step.Forever -> inner(step.steps, path)
  else -> listOf(path)
}

private fun inner(steps: List<Step>, path: StepPath) = steps.flatMapIndexed { index, step -> hitsOf(step, path + index) }
