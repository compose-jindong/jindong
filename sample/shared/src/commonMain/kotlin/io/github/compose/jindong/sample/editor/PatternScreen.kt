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

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.compose.jindong.sample.components.Headline
import io.github.compose.jindong.sample.components.Horizon
import io.github.compose.jindong.sample.components.NameStrip
import io.github.compose.jindong.sample.components.WritingColumn
import io.github.compose.jindong.sample.intro.FirstWave
import io.github.compose.jindong.sample.pattern.Knob
import io.github.compose.jindong.sample.pattern.KnobKind
import io.github.compose.jindong.sample.pattern.get
import io.github.compose.jindong.sample.pattern.recipes
import io.github.compose.jindong.sample.sand.DuneStage
import io.github.compose.jindong.sample.theme.JindongTheme
import kotlin.math.abs

/**
 * The whole screen is the logo. You write on the yellow ground, the wave shows what you wrote, and you
 * feel it on the orange ground, which is where the thumb is.
 */
@Composable
fun PatternScreen(navigation: @Composable (Modifier) -> Unit, onFirstWave: (FirstWave) -> Unit) {
  val editor = rememberPatternEditor()
  val feel = rememberFeel()
  Horizon(
    writing = { modifier, isShort -> Writing(editor, feel, modifier, isShort) },
    wave = { modifier, baseline ->
      val isFirst = editor.index == 0 && !editor.isChanged
      Wave(editor, feel, modifier.onGloballyPositioned { if (isFirst) onFirstWave(FirstWave(it.boundsInWindow(), baseline)) }, baseline)
    },
    ground = { isWide -> Ground(editor, feel, isWide, navigation) },
  )
}

/** The name of the pattern and its code. */
@Composable
private fun Writing(editor: PatternEditor, feel: Feel, modifier: Modifier, isShort: Boolean) {
  val playing by remember(editor, feel) {
    derivedStateOf {
      val ms = feel.playhead.positionMs
      val hill = if (feel.playhead.isPlaying) editor.dunes.hills.indexOfFirst { ms >= it.startMs && ms < it.endMs } else -1
      editor.hits.getOrNull(hill)
    }
  }
  WritingColumn(modifier) {
    Headline(editor.recipe.name, editor.recipe.moment, isShort) { if (editor.isChanged) CompareAction(editor, feel) }
    CodePanel(
      score = editor.score,
      selected = editor.knob,
      playing = playing,
      onSelect = editor::select,
      onChange = { knob, value -> if (editor.change(knob, value)) feel.notch(knob, editor.score[knob]) },
      onChangeEnd = { feel.play(editor.pattern) },
      modifier = Modifier.padding(top = if (isShort) 0.dp else 10.dp, bottom = 12.dp),
      isDense = isShort,
    )
  }
}

/** Switches between the original and the version of the user, and plays the one that it shows. */
@Composable
private fun CompareAction(editor: PatternEditor, feel: Feel) {
  val colors = JindongTheme.colors
  Box(
    Modifier
      .heightIn(min = 48.dp)
      .clip(CircleShape)
      .clickable(role = Role.Button, onClickLabel = "Compare") {
        editor.compare()
        feel.play(editor.pattern)
      }
      .padding(horizontal = 10.dp),
    contentAlignment = Alignment.Center,
  ) {
    Text(if (editor.showsOriginal) "Show yours" else "Show original", style = JindongTheme.typography.label, color = colors.codeCall)
  }
}

/** The wave. A tap plays it, or stops it when it repeats. A hill follows the finger: up is stronger, and to the right is longer. */
@Composable
private fun Wave(editor: PatternEditor, feel: Feel, modifier: Modifier, baseline: Float) {
  var knowsHowToPull by rememberSaveable { mutableStateOf(false) }
  val showsPull = !knowsHowToPull && !editor.isChanged
  Box(modifier.fillMaxWidth()) {
    Hills(editor, feel, Modifier.fillMaxSize(), showsPull, baseline, onPull = { knowsHowToPull = true })
    if (showsPull) {
      Text(
        "Drag a hill: up is stronger, right is longer",
        Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp),
        style = JindongTheme.typography.caption,
        color = JindongTheme.colors.onDown,
      )
    }
  }
}

@Composable
private fun Hills(editor: PatternEditor, feel: Feel, modifier: Modifier, showsPull: Boolean, baseline: Float, onPull: () -> Unit) {
  val pulled by rememberUpdatedState(onPull)
  DuneStage(
    editor.dunes,
    feel.playhead,
    editor.hill,
    modifier
      .semantics { contentDescription = "Wave of the pattern, ${editor.pattern.events.size} vibrations" }
      .pointerInput(editor, feel) {
        awaitEachGesture {
          val down = awaitFirstDown()
          val hill = editor.dunes.hillAt(down.position.x / size.width)
          val recipe = editor.recipe
          var pull: Pull? = null
          var isReleased = false
          try {
            while (true) {
              val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
              // Another finger can open another pattern at the same time.
              if (change == null || editor.recipe != recipe) break
              if (!change.pressed) {
                // The system ends a gesture that it takes over with a consumed release.
                isReleased = !change.isConsumed
                break
              }
              val moved = change.position - down.position
              if (pull == null && moved.getDistance() > viewConfiguration.touchSlop) {
                pull = editor.pull(hill, isVertical = abs(moved.y) > abs(moved.x))
                editor.hold()
                if (pull != null) pulled()
              }
              pull?.let { active ->
                change.consume()
                val part = if (active.isVertical) -moved.y / (size.height * 0.5f) else moved.x / size.width
                val value = active.valueAt(part, editor.dunes.spanMs)
                if (editor.change(active.knob, value)) feel.notch(active.knob, editor.score[active.knob])
              }
            }
          } finally {
            editor.letGo()
          }
          if (isReleased) if (pull == null) feel.toggle(editor.pattern) else feel.play(editor.pattern)
        }
      },
    showsPull,
    baseline,
  )
}

/** A hill in the hand of the user. */
private class Pull(val knob: Knob, val isVertical: Boolean, private val start: Float, private val repeatIndex: Int) {
  fun valueAt(part: Float, spanMs: Float): Float = when {
    !isVertical -> start + part * spanMs

    // A fade gets weaker by a fixed amount each time, so a hill that rises means a smaller loss.
    knob.kind == KnobKind.Loss -> start - part / maxOf(repeatIndex, 1)

    else -> start + part
  }
}

private fun PatternEditor.pull(hill: Int, isVertical: Boolean): Pull? {
  val knob = touch(hill, isVertical) ?: return null
  return Pull(knob, isVertical, score[knob], hits.take(hill).count { it == knob.path })
}

/** Everything the thumb needs: one number to change, the button to feel it, and the next pattern. */
@Composable
private fun Ground(editor: PatternEditor, feel: Feel, isWide: Boolean, navigation: @Composable (Modifier) -> Unit) {
  val slider = @Composable { modifier: Modifier ->
    KnobSlider(
      name = "${editor.score.nameOf(editor.knob)}, ${editor.knob.kind.label.lowercase()}",
      kind = editor.knob.kind,
      value = editor.score[editor.knob],
      onChange = { if (editor.change(editor.knob, it)) feel.notch(editor.knob, editor.score[editor.knob]) },
      onChangeEnd = { feel.play(editor.pattern) },
      modifier = modifier,
    )
  }
  val strip = @Composable { modifier: Modifier ->
    NameStrip(
      recipes.map { it.name },
      editor.index,
      onSelect = { index ->
        editor.open(index)
        feel.play(editor.pattern)
      },
      modifier,
    )
  }
  if (isWide) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      slider(Modifier.weight(0.42f))
      PatternButton(editor.pattern, feel, Modifier.weight(0.58f))
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
      strip(Modifier.weight(1f))
      navigation(Modifier.width(270.dp))
    }
  } else {
    slider(Modifier)
    PatternButton(editor.pattern, feel, Modifier.padding(top = 4.dp, bottom = 8.dp))
    strip(Modifier)
    navigation(Modifier.padding(top = 8.dp))
  }
}
