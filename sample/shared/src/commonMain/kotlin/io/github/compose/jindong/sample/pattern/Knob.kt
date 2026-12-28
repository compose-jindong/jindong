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
import kotlin.math.roundToInt

/** @param widest the longest text of a value in the code */
enum class KnobKind(val label: String, val range: ClosedFloatingPointRange<Float>, val step: Float, val widest: String) {
  Length("Length", 5f..400f, 5f, "400"),
  PeakAt("Peak at", 5f..395f, 5f, "395"),
  Strength("Strength", 0.05f..1f, 0.05f, "0.75f"),
  Sharpness("Sharpness", 0f..1f, 0.05f, "0.75f"),
  Loss("Loss each time", 0f..0.3f, 0.05f, "0.15f"),
  Pause("Pause", 0f..800f, 10f, "800"),
  Times("Times", 1f..8f, 1f, "8"),
  ;

  /** How many values lie between the smallest and the largest one. */
  val stepsBetween: Int get() = ((range.endInclusive - range.start) / step).roundToInt() - 1
}

/** A number in the code that the user can change. */
@Immutable
data class Knob(val path: StepPath, val kind: KnobKind)

/** The nearest value that [kind] can have. */
fun KnobKind.snap(value: Float): Float {
  val steps = ((value - range.start) / step).roundToInt()
  // Rounded to 2 decimals, so that 0.05 steps do not print as 0.15000001.
  return (((range.start + steps * step) * 100).roundToInt() / 100f).coerceIn(range)
}

operator fun Score.get(path: StepPath): Step = path.drop(1).fold(steps[path.first()]) { step, index -> step.children()[index] }

operator fun Score.get(knob: Knob): Float {
  val step = this[knob.path]
  return when (knob.kind) {
    KnobKind.Length -> when (step) {
      is Step.Buzz -> step.ms
      is Step.Swell -> step.ms
      is Step.Fade -> step.ms
      else -> 0
    }.toFloat()

    KnobKind.PeakAt -> (step as Step.Swell).peakMs.toFloat()

    KnobKind.Strength -> when (step) {
      is Step.Buzz -> step.strength
      is Step.Tap -> step.strength
      is Step.Swell -> step.strength
      else -> 1f
    }

    KnobKind.Sharpness -> (step as Step.Tap).sharpness

    KnobKind.Loss -> (step as Step.Fade).loss

    KnobKind.Pause -> (if (step is Step.Fade) step.pauseMs else (step as Step.Pause).ms).toFloat()

    KnobKind.Times -> (if (step is Step.Fade) step.times else (step as Step.Repeat).times).toFloat()
  }
}

/** Every number in the code, from top to bottom. */
fun Score.knobs(): List<Knob> = codeLines().flatMap { it.pieces }.mapNotNull { it.knob }.distinct()

/** A copy with [value] at [knob]. */
fun Score.with(knob: Knob, value: Float): Score = Score(steps.replace(knob.path) { it.with(knob.kind, value) })

private fun Step.with(kind: KnobKind, value: Float): Step {
  val whole = value.roundToInt()
  return when (this) {
    is Step.Buzz -> if (kind == KnobKind.Length) copy(ms = whole) else copy(strength = value)

    is Step.Tap -> if (kind == KnobKind.Sharpness) copy(sharpness = value) else copy(strength = value)

    is Step.Swell -> when (kind) {
      KnobKind.Length -> copy(ms = maxOf(whole, 10), peakMs = minOf(peakMs, maxOf(whole, 10) - 5))
      KnobKind.PeakAt -> copy(peakMs = minOf(whole, ms - 5))
      else -> copy(strength = value)
    }

    is Step.Pause -> copy(ms = whole)

    is Step.Fade -> when (kind) {
      KnobKind.Length -> copy(ms = whole)
      KnobKind.Loss -> copy(loss = value)
      KnobKind.Pause -> copy(pauseMs = whole)
      else -> copy(times = whole)
    }

    is Step.Repeat -> copy(times = whole)

    is Step.Forever -> this
  }
}

private fun Step.children(): List<Step> = when (this) {
  is Step.Repeat -> steps
  is Step.Forever -> steps
  else -> emptyList()
}

private fun List<Step>.replace(path: StepPath, change: (Step) -> Step): List<Step> = mapIndexed { index, step ->
  when {
    index != path.first() -> step
    path.size == 1 -> change(step)
    step is Step.Repeat -> step.copy(steps = step.steps.replace(path.drop(1), change))
    step is Step.Forever -> step.copy(steps = step.steps.replace(path.drop(1), change))
    else -> step
  }
}

/** What moves when the user pulls a hill up or down. A fade always starts at full strength, so its loss changes. */
fun Score.strengthKnob(path: StepPath): Knob = Knob(path, if (this[path] is Step.Fade) KnobKind.Loss else KnobKind.Strength)

/** What moves when the user makes a hill wider. An impact has no length. */
fun Score.lengthKnob(path: StepPath): Knob? = if (this[path] is Step.Tap) null else Knob(path, KnobKind.Length)
