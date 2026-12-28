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
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import io.github.compose.jindong.core.model.HapticPattern
import io.github.compose.jindong.sample.pattern.Knob
import io.github.compose.jindong.sample.pattern.KnobKind
import io.github.compose.jindong.sample.pattern.Recipe
import io.github.compose.jindong.sample.pattern.Score
import io.github.compose.jindong.sample.pattern.Step
import io.github.compose.jindong.sample.pattern.StepPath
import io.github.compose.jindong.sample.pattern.get
import io.github.compose.jindong.sample.pattern.hits
import io.github.compose.jindong.sample.pattern.knobs
import io.github.compose.jindong.sample.pattern.lengthKnob
import io.github.compose.jindong.sample.pattern.recipes
import io.github.compose.jindong.sample.pattern.snap
import io.github.compose.jindong.sample.pattern.strengthKnob
import io.github.compose.jindong.sample.pattern.toPattern
import io.github.compose.jindong.sample.pattern.with
import io.github.compose.jindong.sample.sand.Dunes

/** The pattern on the screen. The code, the wave, and the vibration all come from [score]. */
@Stable
class PatternEditor(index: Int = 0) {
  var index by mutableIntStateOf(index)
    private set

  /** The version of the user for each pattern. */
  private val mine = recipes.map { it.score }.toMutableStateList()

  /** Shows the original again, to compare it with the version of the user. */
  var showsOriginal by mutableStateOf(false)
    private set

  val score: Score get() = if (showsOriginal) recipe.score else mine[index]

  /** The number that the slider changes. */
  var knob by mutableStateOf(firstKnob(recipes[index].score))
    private set

  /** The hill with the handle. A repeated line has several hills, and the user can touch any of them. */
  var hill by mutableIntStateOf(firstHill(recipes[index].score))
    private set

  /** Holds the time scale while a finger changes the pattern, so that the hills do not run away from it. */
  private var heldSpan by mutableStateOf<Float?>(null)

  val recipe: Recipe get() = recipes[index]
  val isChanged: Boolean get() = mine[index] != recipe.score
  val pattern: HapticPattern by derivedStateOf { score.toPattern() }
  val hits: List<StepPath> by derivedStateOf { score.hits() }
  val dunes: Dunes by derivedStateOf { Dunes(pattern, heldSpan ?: Dunes.spanFor(pattern)) }

  fun open(newIndex: Int) {
    if (newIndex == index) return
    index = newIndex
    heldSpan = null
    showsOriginal = false
    knob = firstKnob(score)
    hill = firstHill(score)
  }

  fun compare() {
    showsOriginal = !showsOriginal
    hill = hill.coerceAtMost(hits.lastIndex)
  }

  fun select(newKnob: Knob) {
    knob = newKnob
    // Each vibration of a fade is weaker than the one before, so the last one shows a change best.
    hill = if (newKnob.kind == KnobKind.Loss) hits.lastIndexOf(newKnob.path) else hits.indexOf(newKnob.path)
  }

  /** Returns whether the pattern changed. */
  fun change(target: Knob, value: Float): Boolean {
    val changed = score.with(target, target.kind.snap(value))
    if (changed == score) return false
    // A change to the original starts a new version.
    mine[index] = changed
    showsOriginal = false
    hill = hill.coerceAtMost(hits.lastIndex)
    return true
  }

  fun hold() {
    heldSpan = dunes.spanMs
  }

  fun letGo() {
    heldSpan = null
  }

  fun touch(newHill: Int, isVertical: Boolean): Knob? {
    val path = hits.getOrNull(newHill) ?: return null
    // A fade starts at full strength, whatever its loss is.
    if (isVertical && score[path] is Step.Fade && hits.indexOf(path) == newHill) return null
    val touched = (if (isVertical) score.strengthKnob(path) else score.lengthKnob(path)) ?: return null
    knob = touched
    hill = newHill
    return touched
  }

  companion object {
    // The numbers are enough to restore a pattern, because its lines never change.
    val Saver = listSaver<PatternEditor, Float>(
      save = { editor ->
        val place = listOf(editor.index, editor.hill, editor.score.knobs().indexOf(editor.knob), if (editor.showsOriginal) 1 else 0)
        place.map { it.toFloat() } + editor.mine.flatMap { score -> score.knobs().map { score[it] } }
      },
      restore = { saved ->
        val (index, hill, knob, original) = saved.map { it.toInt() }
        PatternEditor(index).apply {
          val values = saved.drop(4).iterator()
          mine.forEachIndexed { i, score -> mine[i] = score.knobs().fold(score) { restored, knob -> restored.with(knob, values.next()) } }
          showsOriginal = original == 1
          this.hill = hill
          this.knob = score.knobs()[knob]
        }
      },
    )

    private fun firstKnob(score: Score): Knob = score.strengthKnob(score.hits().first())

    private fun firstHill(score: Score): Int = if (firstKnob(score).kind == KnobKind.Loss) score.hits().lastIndex else 0
  }
}

@Composable
fun rememberPatternEditor(): PatternEditor = rememberSaveable(saver = PatternEditor.Saver) { PatternEditor() }

/** What the number belongs to, in words. Lines of the same kind are numbered. */
internal fun Score.nameOf(knob: Knob): String {
  val name = nameOf(this[knob.path])
  val alike = knobs().map { it.path }.distinct().filter { nameOf(this[it]) == name }
  return if (alike.size > 1) "$name ${alike.indexOf(knob.path) + 1}" else name
}

private fun nameOf(step: Step): String = when (step) {
  is Step.Buzz -> "Haptic"
  is Step.Tap -> "Transient"
  is Step.Swell -> "Continuous"
  is Step.Pause -> "Delay"
  is Step.Fade -> "Fade"
  is Step.Repeat -> "Repeat"
  is Step.Forever -> "Loop"
}
