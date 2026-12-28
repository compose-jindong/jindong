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

/** A part of a line. A number that the user can change has a [knob]. */
@Immutable
data class CodePiece(val text: String, val knob: Knob? = null, val isCall: Boolean = false)

@Immutable
data class CodeLine(val indent: Int, val pieces: List<CodePiece>)

/** The Kotlin code that plays this pattern when `key` changes. */
fun Score.codeLines(): List<CodeLine> = buildList {
  add(line(0, call("Jindong"), text("(key) {")))
  steps.forEachIndexed { index, step -> addStep(step, listOf(index), 1) }
  add(line(0, text("}")))
}

/** The same code as [codeLines], ready to paste. */
fun Score.code(): String = codeLines().joinToString("\n") { line ->
  "    ".repeat(line.indent) + line.pieces.joinToString("") { it.text }
}

/** The code with everything that a project needs to run it. */
fun Score.snippet(): String {
  val calls = codeLines().flatMap { it.pieces }.filter { it.isCall }.map { it.text }.toSet()
  val imports = calls.mapNotNull {
    when (it) {
      "Jindong" -> "io.github.compose.jindong.Jindong"
      "hapticCurve" -> "io.github.compose.jindong.core.dsl.hapticCurve"
      "Custom" -> "io.github.compose.jindong.core.model.HapticIntensity"
      "point" -> null
      else -> "io.github.compose.jindong.dsl.$it"
    }
  } + "io.github.compose.jindong.core.ms"
  val lines = listOf(
    "// Gradle: implementation(\"io.github.compose-jindong:jindong-compose:<version>\")",
    imports.sorted().joinToString("\n") { "import $it" },
    "",
    "// Call this in a composable. It plays each time `key` changes.",
  )
  val stop = if (steps.any { it is Step.Forever }) listOf("// It rings until this leaves the composition.") else emptyList()
  return (lines + stop + code()).joinToString("\n")
}

private fun MutableList<CodeLine>.addStep(step: Step, path: StepPath, indent: Int) {
  fun number(kind: KnobKind, value: Number) = CodePiece(print(kind, value.toFloat()), Knob(path, kind))
  when (step) {
    is Step.Buzz -> add(
      line(
        indent, call("Haptic"), text("("), number(KnobKind.Length, step.ms), text(".ms, "),
        text("HapticIntensity."), call("Custom"), text("("), number(KnobKind.Strength, step.strength), text("))"),
      ),
    )

    is Step.Tap -> add(
      line(
        indent, call("Transient"), text("(HapticIntensity."), call("Custom"), text("("),
        number(KnobKind.Strength, step.strength), text("), "), text("sharpness = "),
        number(KnobKind.Sharpness, step.sharpness), text(")"),
      ),
    )

    is Step.Swell -> {
      add(
        line(
          indent,
          call("Continuous"),
          text("("),
          number(KnobKind.Length, step.ms),
          text(".ms, "),
          text("intensityCurve = "),
          call("hapticCurve"),
          text(" {"),
        ),
      )
      add(line(indent + 1, call("point"), text("(0.ms, 0f)")))
      add(
        line(
          indent + 1,
          call("point"),
          text("("),
          number(KnobKind.PeakAt, step.peakMs),
          text(".ms, "),
          number(KnobKind.Strength, step.strength),
          text(")"),
        ),
      )
      add(line(indent + 1, call("point"), text("("), number(KnobKind.Length, step.ms), text(".ms, 0f)")))
      add(line(indent, text("})")))
    }

    is Step.Pause -> add(line(indent, call("Delay"), text("("), number(KnobKind.Pause, step.ms), text(".ms)")))

    is Step.Fade -> {
      add(line(indent, call("RepeatWithIndex"), text("("), number(KnobKind.Times, step.times), text(") { index ->")))
      add(
        line(
          indent + 1, call("Haptic"), text("("), number(KnobKind.Length, step.ms), text(".ms, "),
          text("HapticIntensity."), call("Custom"), text("(1f - index * "), number(KnobKind.Loss, step.loss), text("))"),
        ),
      )
      add(line(indent + 1, call("Delay"), text("("), number(KnobKind.Pause, step.pauseMs), text(".ms)")))
      add(line(indent, text("}")))
    }

    is Step.Repeat -> {
      add(line(indent, call("Repeat"), text("("), number(KnobKind.Times, step.times), text(") {")))
      step.steps.forEachIndexed { index, inner -> addStep(inner, path + index, indent + 1) }
      add(line(indent, text("}")))
    }

    is Step.Forever -> {
      add(line(indent, call("RepeatForever"), text(" {")))
      step.steps.forEachIndexed { index, inner -> addStep(inner, path + index, indent + 1) }
      add(line(indent, text("}")))
    }
  }
}

private fun line(indent: Int, vararg pieces: CodePiece) = CodeLine(indent, pieces.toList())
private fun call(name: String) = CodePiece(name, isCall = true)
private fun text(text: String) = CodePiece(text)

/** Prints a value as Kotlin: `60` for a time or a count, `0.75f` for a strength. */
private fun print(kind: KnobKind, value: Float): String {
  if (kind.step >= 1f) return value.roundToInt().toString()
  val hundredths = (value * 100).roundToInt()
  val decimals = (hundredths % 100).toString().padStart(2, '0').trimEnd('0')
  return if (decimals.isEmpty()) "${hundredths / 100}f" else "${hundredths / 100}.${decimals}f"
}

/** A value as people read it, for the slider and for a screen reader. */
fun KnobKind.describe(value: Float): String = when (this) {
  KnobKind.Length, KnobKind.PeakAt, KnobKind.Pause -> "${value.roundToInt()} ms"
  KnobKind.Times -> "${value.roundToInt()}"
  else -> print(this, value).removeSuffix("f")
}
