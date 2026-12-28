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
package io.github.compose.jindong.sample

import androidx.compose.runtime.saveable.SaverScope
import io.github.compose.jindong.sample.editor.PatternEditor
import io.github.compose.jindong.sample.examples.Change
import io.github.compose.jindong.sample.examples.notch
import io.github.compose.jindong.sample.examples.with
import io.github.compose.jindong.sample.pattern.Knob
import io.github.compose.jindong.sample.pattern.KnobKind
import io.github.compose.jindong.sample.pattern.Score
import io.github.compose.jindong.sample.pattern.Step
import io.github.compose.jindong.sample.pattern.codeLines
import io.github.compose.jindong.sample.pattern.get
import io.github.compose.jindong.sample.pattern.hits
import io.github.compose.jindong.sample.pattern.knobs
import io.github.compose.jindong.sample.pattern.recipes
import io.github.compose.jindong.sample.pattern.snap
import io.github.compose.jindong.sample.pattern.toPattern
import io.github.compose.jindong.sample.pattern.with
import io.github.compose.jindong.sample.sand.Dunes
import io.github.compose.jindong.sample.sand.SandMotion
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ScoreTest {
  @Test
  fun codeIsTheKotlinThatPlaysThePattern() {
    val score = Score(Step.Repeat(2, listOf(Step.Buzz(60, 0.75f), Step.Pause(80))), Step.Tap(1f, 0.5f))
    assertEquals(
      """
      Jindong(key) {
          Repeat(2) {
              Haptic(60.ms, HapticIntensity.Custom(0.75f))
              Delay(80.ms)
          }
          Transient(HapticIntensity.Custom(1f), sharpness = 0.5f)
      }
      """.trimIndent(),
      score.code(),
    )
  }

  @Test
  fun everyVibrationKnowsItsStepAndHasOneHill() = recipes.forEach { recipe ->
    val pattern = recipe.score.toPattern()
    assertEquals(pattern.events.size, recipe.score.hits().size, recipe.name)
    assertEquals(pattern.events.size, Dunes(pattern).hills.size, recipe.name)
  }

  @Test
  fun everyNumberCanTakeItsWholeRange() = recipes.forEach { recipe ->
    recipe.score.knobs().forEach { knob ->
      listOf(knob.kind.range.start, knob.kind.range.endInclusive).forEach { value ->
        val changed = recipe.score.with(knob, value)
        val pattern = changed.toPattern()
        assertEquals(pattern.events.size, changed.hits().size, "${recipe.name} $knob $value")
        Dunes(pattern)
      }
    }
  }

  @Test
  fun changingANumberChangesOnlyThatNumber() {
    val score = Score(Step.Repeat(2, listOf(Step.Buzz(60, 0.75f), Step.Pause(80))))
    val knob = Knob(listOf(0, 0), KnobKind.Strength)
    val changed = score.with(knob, 0.5f)
    assertEquals(0.5f, changed[knob])
    assertEquals(score.code().replace("0.75f", "0.5f"), changed.code())
  }

  @Test
  fun everyPatternKeepsItsChangesAndCanShowTheOriginal() {
    val editor = PatternEditor()
    editor.change(editor.knob, 0.9f)
    val mine = editor.score
    editor.open(1)
    editor.open(0)
    assertEquals(mine, editor.score)
    editor.compare()
    assertEquals(recipes[0].score, editor.score)
    val restored = PatternEditor.Saver.run { restore(SaverScope { true }.save(editor)!!)!! }
    assertEquals(recipes[0].score, restored.score)
    restored.compare()
    assertEquals(mine, restored.score)
  }

  @Test
  fun theFirstHillOfAFadeHasNoStrengthToChange() {
    val editor = PatternEditor(recipes.indexOfFirst { it.name == "Fade out" })
    assertEquals(null, editor.touch(0, isVertical = true))
    assertEquals(KnobKind.Loss, editor.touch(4, isVertical = true)?.kind)
  }

  @Test
  fun aStrengthSnapsToAValueThatPrintsShort() {
    assertEquals(0.15f, KnobKind.Strength.snap(0.1499f))
    assertEquals(1f, KnobKind.Strength.snap(3f))
  }

  @Test
  fun thePatternPassesTheWholeWaveOnceAndTheSandComesToRest() = recipes.forEach { recipe ->
    val pattern = recipe.score.toPattern()
    val dunes = Dunes(pattern)
    val motion = SandMotion()
    val passed = BooleanArray(motion.ago.size)
    val passedAt = FloatArray(motion.ago.size)
    var frames = 0
    do {
      val positionMs = minOf(frames * FRAME_MS, pattern.durationMs.toFloat())
      val isMoving = motion.advance(dunes, positionMs, positionMs < pattern.durationMs, FRAME_MS / 1000f)
      frames++
      assertTrue(frames * FRAME_MS < pattern.durationMs + 1200, "${recipe.name} still moves after $frames frames")
      motion.ago.forEachIndexed { i, ago ->
        if (ago == SandMotion.AT_REST) return@forEachIndexed
        val at = frames * FRAME_MS - ago * 1000f
        if (passed[i]) assertEquals(passedAt[i], at, 2f, "sample $i was passed twice")
        passed[i] = true
        passedAt[i] = at
      }
    } while (isMoving)
    dunes.force.forEachIndexed { i, force -> assertTrue(force == 0f || passed[i], "sample $i was not passed") }
  }

  @Test
  fun aPatternThatStartsAgainDoesNotStirItsEnd() {
    val dunes = Dunes(recipes.first().score.toPattern())
    val motion = SandMotion()
    motion.advance(dunes, positionMs = 100f, isPlaying = true, seconds = 0.016f)
    motion.rest()
    motion.advance(dunes, positionMs = 0f, isPlaying = true, seconds = 0.016f)
    motion.advance(dunes, positionMs = 16f, isPlaying = true, seconds = 0.016f)
    motion.ago.forEachIndexed { i, ago -> assertTrue(ago == SandMotion.AT_REST || dunes.timeOf(i) <= 16f) }
  }

  @Test
  fun aLateFrameStillStirsTheWholeWave() {
    val pattern = recipes.first().score.toPattern()
    val dunes = Dunes(pattern)
    val motion = SandMotion()
    motion.advance(dunes, positionMs = 0f, isPlaying = true, seconds = 0.016f)
    motion.advance(dunes, pattern.durationMs.toFloat(), isPlaying = false, seconds = 0.4f)
    motion.advance(dunes, pattern.durationMs.toFloat(), isPlaying = false, seconds = 0.05f)
    dunes.force.forEachIndexed { i, force -> assertTrue(force == 0f || motion.ago[i] != SandMotion.AT_REST, "sample $i") }
  }

  @Test
  fun aStruckHillThrowsItsSandAndComesToRest() {
    val dunes = Dunes(recipes.first().score.toPattern())
    val motion = SandMotion()
    motion.strike(dunes, dunes.hills[1])
    dunes.force.indices.forEach { i ->
      val isStruck = dunes.timeOf(i) in dunes.hills[1].startMs..dunes.hills[1].endMs
      assertEquals(isStruck, motion.ago[i] == 0f, "sample $i")
    }
    repeat(70) { motion.settle(FRAME_MS / 1000f) }
    assertTrue(!motion.isMoving)
  }

  @Test
  fun eachNotchOfTheSliderCountsOnce() {
    assertEquals((0..10).toList(), (0..10).map { notch(it / 10f) })
    assertEquals(5, notch(0.55f))
  }

  @Test
  fun aRemixAppliesEveryChange() {
    val original = recipes.first().score.toPattern()
    assertEquals(original, original.with(emptyList()))
    val twice = original.with(listOf(Change.Slower, Change.Twice))
    assertEquals(original.events.size * 2, twice.events.size)
    assertEquals((original.durationMs * 1.5f).toLong() * 2, twice.durationMs)
  }

  private fun Score.code(): String = codeLines().joinToString("\n") { line ->
    "    ".repeat(line.indent) + line.pieces.joinToString("") { it.text }
  }

  private companion object {
    const val FRAME_MS = 16.667f
  }
}
