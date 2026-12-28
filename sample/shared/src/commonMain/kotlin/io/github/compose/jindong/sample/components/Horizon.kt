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
package io.github.compose.jindong.sample.components

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.compose.jindong.sample.components.JindongIcons
import io.github.compose.jindong.sample.editor.GROUND_MARGIN
import io.github.compose.jindong.sample.sand.BASELINE
import io.github.compose.jindong.sample.sand.groundSpecks
import io.github.compose.jindong.sample.sand.rememberGrain
import io.github.compose.jindong.sample.theme.JindongTheme

/**
 * The layout of the logo: [writing] on the yellow ground, the [wave] on the horizon, and on the orange
 * [ground] everything that the thumb needs. A wide window puts the writing next to the wave.
 */
@Composable
fun Horizon(
  writing: @Composable (modifier: Modifier, isShort: Boolean) -> Unit,
  wave: @Composable (modifier: Modifier, baseline: Float) -> Unit,
  ground: @Composable ColumnScope.(isWide: Boolean) -> Unit,
) {
  val colors = JindongTheme.colors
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
          writing(
            Modifier.weight(0.42f).fillMaxHeight().windowInsetsPadding(insets.only(WindowInsetsSides.Start + WindowInsetsSides.Top)),
            isShort,
          )
          wave(Modifier.weight(0.58f).fillMaxHeight(), 0.86f)
        }
      } else {
        // The wave is large where there is room, and never pushes the code off a small screen.
        val waveHeight = (if (isShort) 130.dp else (height * 0.27f).coerceAtMost(340.dp)) * (if (isLargeText) 0.75f else 1f)
        writing(
          Modifier.weight(1f).windowInsetsPadding(insets.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
          isShort,
        )
        wave(Modifier.fillMaxWidth().height(waveHeight), BASELINE)
      }
      Column(
        Modifier
          .fillMaxWidth()
          .background(colors.calmDown)
          .background(specks)
          .windowInsetsPadding(insets.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)),
      ) { ground(isWide) }
    }
  }
}

/** From here on, text needs room more than the picture does. */
private const val LARGE_TEXT = 1.3f

@Composable
fun WritingColumn(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
  val scroll = rememberScrollState()
  Column(modifier.fillMaxWidth().fadeAtEnd(scroll).verticalScroll(scroll).padding(horizontal = 12.dp), content = content)
}

/** What the screen shows, and the moment it is for. */
@Composable
fun Headline(name: String, moment: String, isShort: Boolean, action: @Composable () -> Unit) {
  val colors = JindongTheme.colors
  Row(Modifier.fillMaxWidth().padding(start = 8.dp, top = if (isShort) 4.dp else 12.dp), verticalAlignment = Alignment.Top) {
    Column(Modifier.weight(1f)) {
      Text(
        name,
        style = if (isShort) JindongTheme.typography.title else JindongTheme.typography.wordmark,
        color = colors.ink,
        modifier = Modifier.semantics { heading() },
      )
      if (LocalDensity.current.fontScale <= LARGE_TEXT) Text(moment, style = JindongTheme.typography.body, color = colors.codeSoft)
    }
    action()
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

/** The large button. A finger triggers it when it lands. */
@Composable
fun FeelButton(title: String, caption: String, onPress: () -> Unit, modifier: Modifier = Modifier, canStop: Boolean = false) {
  val colors = JindongTheme.colors
  val press by rememberUpdatedState(onPress)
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
      .clickable(role = Role.Button, onClickLabel = if (canStop) "Stop" else "Play", onClick = { press() })
      // A click, for keyboards and screen readers, would wait for the finger to leave.
      .pointerInput(Unit) {
        awaitEachGesture {
          val down = awaitFirstDown().also { it.consume() }
          isPressed = true
          press()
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
      Text(if (canStop) "Stop" else title, style = JindongTheme.typography.title, color = colors.calmUp)
      if (LocalDensity.current.fontScale <= LARGE_TEXT) {
        Text(caption, style = JindongTheme.typography.caption, color = colors.calmUp.copy(alpha = 0.85f))
      }
    }
  }
}

/** Names to choose from. */
@Composable
fun NameStrip(names: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
  val colors = JindongTheme.colors
  val list = rememberLazyListState(selected)
  LaunchedEffect(selected) { list.animateScrollToItem(maxOf(0, selected - 1)) }
  LazyRow(modifier, state = list, contentPadding = PaddingValues(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
    itemsIndexed(names) { index, name ->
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
        Text(name, style = JindongTheme.typography.heading, color = if (isSelected) colors.calmDown else colors.onDown)
      }
    }
  }
}
