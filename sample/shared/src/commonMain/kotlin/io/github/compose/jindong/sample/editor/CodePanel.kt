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

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.compose.jindong.sample.pattern.CodeLine
import io.github.compose.jindong.sample.pattern.CodePiece
import io.github.compose.jindong.sample.pattern.Knob
import io.github.compose.jindong.sample.pattern.Score
import io.github.compose.jindong.sample.pattern.StepPath
import io.github.compose.jindong.sample.pattern.codeLines
import io.github.compose.jindong.sample.pattern.describe
import io.github.compose.jindong.sample.pattern.get
import io.github.compose.jindong.sample.theme.JindongTheme

/**
 * The pattern as code. A number changes when the user drags it sideways.
 *
 * @param playing the step that the device plays right now
 */
@Composable
fun CodePanel(
  score: Score,
  selected: Knob,
  playing: StepPath?,
  onSelect: (Knob) -> Unit,
  onChange: (Knob, Float) -> Unit,
  onChangeEnd: () -> Unit,
  modifier: Modifier = Modifier,
  isDense: Boolean = false,
) {
  Column(modifier) {
    score.codeLines().forEach { line ->
      val isPlaying = playing != null && line.pieces.any { it.isCall } && line.pieces.any { it.knob?.path == playing }
      // A line with numbers is taller, because fingers have to hit them.
      val lineHeight = when {
        line.pieces.none { it.knob != null } -> 24.dp
        isDense -> 30.dp
        else -> 34.dp
      }
      CodeRow(line, isPlaying, lineHeight) { piece, knob ->
        Number(piece, knob, score, knob == selected, { onSelect(knob) }, { onChange(knob, it) }, onChangeEnd)
      }
    }
  }
}

@Composable
private fun CodeRow(line: CodeLine, isPlaying: Boolean, lineHeight: Dp, number: @Composable (CodePiece, Knob) -> Unit) {
  val colors = JindongTheme.colors
  FlowRow(
    Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(10.dp))
      .background(if (isPlaying) colors.wave.copy(alpha = 0.05f) else colors.wave.copy(alpha = 0f))
      .padding(start = 8.dp + 14.dp * line.indent, end = 4.dp),
    itemVerticalAlignment = Alignment.CenterVertically,
  ) {
    val isLarge = LocalDensity.current.fontScale > 1.3f
    line.phrases(isLarge).forEach { phrase ->
      Row(Modifier.heightIn(min = lineHeight), verticalAlignment = Alignment.CenterVertically) {
        phrase.forEach { piece ->
          if (piece.knob == null) {
            Text(
              piece.text,
              style = JindongTheme.typography.code,
              color = if (piece.isCall) colors.codeCall else colors.codeInk,
              softWrap = false,
            )
          } else {
            number(piece, piece.knob)
          }
        }
      }
    }
  }
}

/** Splits a line where it can wrap: after each comma, and with large text also inside `HapticIntensity.Custom`. */
private fun CodeLine.phrases(isLarge: Boolean): List<List<CodePiece>> = pieces.fold(mutableListOf(mutableListOf<CodePiece>())) { phrases, piece ->
  phrases.last() += piece
  if (piece.text.endsWith(", ") || (isLarge && piece.text.endsWith("HapticIntensity."))) phrases += mutableListOf<CodePiece>()
  phrases
}

@Composable
private fun Number(
  piece: CodePiece,
  knob: Knob,
  score: Score,
  isSelected: Boolean,
  onSelect: () -> Unit,
  onChange: (Float) -> Unit,
  onChangeEnd: () -> Unit,
) {
  val colors = JindongTheme.colors
  val value by rememberUpdatedState(score[knob])
  val change by rememberUpdatedState(onChange)
  var dragged by remember { mutableFloatStateOf(0f) }
  val stepWidth = with(LocalDensity.current) { 9.dp.toPx() }
  val requester = remember { BringIntoViewRequester() }
  // The slider can change a number whose line has scrolled away.
  LaunchedEffect(isSelected, score) { if (isSelected) requester.bringIntoView() }
  val drag = rememberDraggableState { delta ->
    dragged += delta / stepWidth * knob.kind.step
    change(dragged)
  }
  Box(
    Modifier
      .padding(horizontal = 1.dp)
      .bringIntoViewRequester(requester)
      .clip(RoundedCornerShape(8.dp))
      .background(if (isSelected) colors.wave else colors.wave.copy(alpha = 0.07f))
      .selectable(isSelected, onClick = onSelect)
      .draggable(
        drag,
        Orientation.Horizontal,
        onDragStarted = {
          onSelect()
          dragged = value
        },
        onDragStopped = { onChangeEnd() },
      )
      .semantics(mergeDescendants = true) {
        contentDescription = "${score.nameOf(knob)}, ${knob.kind.label}"
        stateDescription = knob.kind.describe(value)
        progressBarRangeInfo = ProgressBarRangeInfo(value, knob.kind.range, knob.kind.stepsBetween)
        setProgress {
          change(it)
          onChangeEnd()
          true
        }
      }
      .padding(horizontal = 5.dp, vertical = 4.dp),
    contentAlignment = Alignment.Center,
  ) {
    // Keeps the width of the longest value, so that the code does not wrap differently during a drag.
    Text(knob.kind.widest, Modifier.alpha(0f).clearAndSetSemantics { }, style = JindongTheme.typography.code, softWrap = false)
    Text(
      piece.text,
      style = JindongTheme.typography.code,
      color = if (isSelected) colors.calmUp else colors.codeValue,
      softWrap = false,
    )
  }
}
