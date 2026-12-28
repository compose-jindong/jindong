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

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import io.github.compose.jindong.rememberHapticPlaybackDiagnostics
import io.github.compose.jindong.sample.components.IconAction
import io.github.compose.jindong.sample.components.JindongIcons
import io.github.compose.jindong.sample.pattern.Knob
import io.github.compose.jindong.sample.pattern.KnobKind
import io.github.compose.jindong.sample.pattern.code
import io.github.compose.jindong.sample.pattern.get
import io.github.compose.jindong.sample.pattern.recipes
import io.github.compose.jindong.sample.pattern.snippet
import io.github.compose.jindong.sample.phone.summary
import io.github.compose.jindong.sample.sand.BASELINE
import io.github.compose.jindong.sample.sand.DuneStage
import io.github.compose.jindong.sample.sand.groundSpecks
import io.github.compose.jindong.sample.sand.rememberGrain
import io.github.compose.jindong.sample.theme.JindongTheme
import kotlinx.coroutines.delay
import kotlin.math.abs

/**
 * The whole screen is the logo. You write on the yellow ground, the wave shows what you wrote, and you
 * feel it on the orange ground, which is where the thumb is.
 */
@Composable
fun PatternScreen(navigation: @Composable (Modifier) -> Unit) {
  val colors = JindongTheme.colors
  val editor = rememberPatternEditor()
  val feel = rememberFeel()
  val specks = rememberGrain(groundSpecks)
  val insets = WindowInsets.safeDrawing
  val isLargeText = LocalDensity.current.fontScale > LARGE_TEXT
  BoxWithConstraints(Modifier.fillMaxSize().background(colors.calmUp).background(specks)) {
    val height = maxHeight
    val isWide = maxWidth > maxHeight
    val isShort = height < 720.dp
    Column(Modifier.fillMaxSize()) {
      if (isWide) {
        // One horizon for both halves: the wave lies directly on the orange ground.
        Row(Modifier.weight(1f)) {
          Writing(
            editor,
            feel,
            Modifier.weight(0.42f).fillMaxHeight().windowInsetsPadding(insets.only(WindowInsetsSides.Start + WindowInsetsSides.Top)),
            isShort,
          )
          Wave(editor, feel, Modifier.weight(0.58f).fillMaxHeight(), baseline = 0.86f)
        }
      } else {
        // The wave is large where there is room, and never pushes the code off a small screen.
        val waveHeight = (if (isShort) 130.dp else (height * 0.27f).coerceAtMost(340.dp)) * (if (isLargeText) 0.75f else 1f)
        Writing(
          editor,
          feel,
          Modifier.weight(1f).windowInsetsPadding(insets.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
          isShort,
        )
        Wave(editor, feel, Modifier.height(waveHeight))
      }
      Ground(editor, feel, isWide, navigation)
    }
  }
}

/** From here on, text needs room more than the picture does. */
private const val LARGE_TEXT = 1.3f

/** The name of the pattern and its code. */
@Composable
private fun Writing(editor: PatternEditor, feel: Feel, modifier: Modifier, isShort: Boolean = false) {
  val colors = JindongTheme.colors
  val playing by remember(editor, feel) {
    derivedStateOf {
      val ms = feel.playhead.positionMs
      val hill = if (feel.playhead.isPlaying) editor.dunes.hills.indexOfFirst { ms >= it.startMs && ms < it.endMs } else -1
      editor.hits.getOrNull(hill)
    }
  }
  val scroll = rememberScrollState()
  Column(modifier.fillMaxWidth().fadeAtEnd(scroll).verticalScroll(scroll).padding(horizontal = 12.dp)) {
    Row(Modifier.fillMaxWidth().padding(start = 8.dp, top = if (isShort) 4.dp else 12.dp), verticalAlignment = Alignment.Top) {
      Column(Modifier.weight(1f)) {
        Text(
          editor.recipe.name,
          style = if (isShort) JindongTheme.typography.title else JindongTheme.typography.wordmark,
          color = colors.ink,
          modifier = Modifier.semantics { heading() },
        )
        if (LocalDensity.current.fontScale <= LARGE_TEXT) {
          Text(editor.recipe.moment, style = JindongTheme.typography.body, color = colors.codeSoft)
        }
      }
      if (editor.isChanged) CompareAction(editor, feel)
      CopyAction(editor)
    }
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

/** Lets the last line fade out while there is more code below it. */
private fun Modifier.fadeAtEnd(scroll: ScrollState): Modifier = graphicsLayer {
  compositingStrategy = if (scroll.canScrollForward) CompositingStrategy.Offscreen else CompositingStrategy.Auto
}.drawWithContent {
  drawContent()
  if (scroll.canScrollForward) {
    val fade = Brush.verticalGradient(listOf(Color.Black, Color.Transparent), size.height - 16.dp.toPx(), size.height)
    drawRect(fade, blendMode = BlendMode.DstIn)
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

@Suppress("DEPRECATION") // LocalClipboard has no way to make a text entry in common code.
@Composable
private fun CopyAction(editor: PatternEditor) {
  val clipboard = LocalClipboardManager.current
  var copied by remember { mutableStateOf<String?>(null) }
  LaunchedEffect(copied) {
    delay(1600)
    copied = null
  }
  IconAction(
    if (copied == null) JindongIcons.Copy else JindongIcons.Check,
    if (copied == null) "Copy the code" else "Copied",
    onClick = {
      val code = editor.score.snippet()
      clipboard.setText(AnnotatedString(code))
      copied = code
    },
    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
  )
}

/** The wave. A tap plays it, or stops it when it repeats. A hill follows the finger: up is stronger, and to the right is longer. */
@Composable
private fun Wave(editor: PatternEditor, feel: Feel, modifier: Modifier, baseline: Float = BASELINE) {
  var knowsHowToPull by rememberSaveable { mutableStateOf(false) }
  Box(modifier.fillMaxWidth()) {
    Hills(editor, feel, Modifier.fillMaxSize(), baseline, onPull = { knowsHowToPull = true })
    if (!knowsHowToPull && !editor.isChanged) {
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
private fun Hills(editor: PatternEditor, feel: Feel, modifier: Modifier, baseline: Float, onPull: () -> Unit) {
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
    RecipeStrip(
      editor.index,
      onSelect = { index ->
        editor.open(index)
        feel.play(editor.pattern)
      },
      modifier,
    )
  }
  Column(
    Modifier
      .fillMaxWidth()
      .background(JindongTheme.colors.calmDown)
      .background(rememberGrain(groundSpecks))
      .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)),
  ) {
    if (isWide) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        slider(Modifier.weight(0.42f))
        PlayButton(editor, feel, Modifier.weight(0.58f))
      }
      Row(verticalAlignment = Alignment.CenterVertically) {
        strip(Modifier.weight(1f))
        navigation(Modifier.width(270.dp))
      }
    } else {
      slider(Modifier)
      PlayButton(editor, feel, Modifier.padding(top = 4.dp, bottom = 8.dp))
      strip(Modifier)
      navigation(Modifier.padding(top = 8.dp))
    }
  }
}

@Composable
private fun PlayButton(editor: PatternEditor, feel: Feel, modifier: Modifier) {
  val colors = JindongTheme.colors
  val pattern = editor.pattern
  val canStop = pattern.isEndless && feel.playhead.isPlaying
  val toggle by rememberUpdatedState { feel.toggle(pattern) }
  var isPressed by remember { mutableStateOf(false) }
  Row(
    modifier
      .padding(horizontal = GROUND_MARGIN)
      .fillMaxWidth()
      .graphicsLayer {
        val sink = if (isPressed) 0.975f else 1f
        scaleX = sink
        scaleY = sink
      }
      .clip(CircleShape)
      .background(colors.wave)
      .heightIn(min = 68.dp)
      .clickable(role = Role.Button, onClickLabel = if (canStop) "Stop" else "Play", onClick = { toggle() })
      // A finger plays when it lands. A click, for keyboards and screen readers, would wait for it to leave.
      .pointerInput(Unit) {
        awaitEachGesture {
          val down = awaitFirstDown().also { it.consume() }
          isPressed = true
          toggle()
          do {
            val stillDown = awaitPointerEvent().changes.any { it.id == down.id && it.pressed }
          } while (stillDown)
          isPressed = false
        }
      }
      .padding(horizontal = 28.dp, vertical = 8.dp),
    horizontalArrangement = Arrangement.spacedBy(16.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(if (canStop) JindongIcons.Stop else JindongIcons.Play, null, Modifier.size(32.dp), colors.calmUp)
    Column {
      Text(if (canStop) "Stop" else "Feel it", style = JindongTheme.typography.title, color = colors.calmUp)
      if (LocalDensity.current.fontScale <= LARGE_TEXT) {
        Text(
          rememberHapticPlaybackDiagnostics(pattern).summary(pattern),
          style = JindongTheme.typography.caption,
          color = colors.calmUp.copy(alpha = 0.85f),
        )
      }
    }
  }
}

/** The patterns, named after the moment they are for. Each one plays as soon as it is chosen. */
@Composable
private fun RecipeStrip(selected: Int, onSelect: (Int) -> Unit, modifier: Modifier) {
  val colors = JindongTheme.colors
  val list = rememberLazyListState(selected)
  LaunchedEffect(selected) { list.animateScrollToItem(maxOf(0, selected - 1)) }
  LazyRow(modifier, state = list, contentPadding = PaddingValues(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
    itemsIndexed(recipes, key = { _, recipe -> recipe.name }) { index, recipe ->
      val isSelected = index == selected
      Box(
        Modifier
          .selectable(isSelected, role = Role.Tab) { onSelect(index) }
          // Looks smaller than it is, so that it does not outshine the button above.
          .padding(horizontal = 2.dp, vertical = 6.dp)
          .defaultMinSize(minHeight = 36.dp)
          .clip(CircleShape)
          .background(if (isSelected) colors.onDown else colors.onDown.copy(alpha = 0f))
          .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
      ) {
        Text(recipe.name, style = JindongTheme.typography.heading, color = if (isSelected) colors.calmDown else colors.onDown)
      }
    }
  }
}
