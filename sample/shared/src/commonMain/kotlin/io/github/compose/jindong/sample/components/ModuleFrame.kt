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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.compose.jindong.sample.theme.JindongTheme

/**
 * Layout of one module. The [stage] stays at the top and the [actions] stay in reach of the thumb, so
 * that every change of the scrolling [controls] can be seen and felt without moving the page. A wide
 * window puts the controls next to the stage.
 */
@Composable
fun ModuleFrame(
  title: String,
  lead: String,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
  stage: (@Composable ColumnScope.() -> Unit)? = null,
  actions: (@Composable RowScope.() -> Unit)? = null,
  controls: @Composable ColumnScope.() -> Unit,
) {
  BoxWithConstraints(
    modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
  ) {
    val isWide = maxWidth > maxHeight
    if (isWide && stage != null) {
      Row(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).fillMaxHeight()) {
          TitleBar(title, onBack)
          Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) { stage() }
          ActionDock(actions)
        }
        ControlList(lead, Modifier.weight(1f).fillMaxHeight(), isLast = true, controls)
      }
    } else {
      Column(Modifier.fillMaxSize()) {
        TitleBar(title, onBack)
        if (stage != null) Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 8.dp), content = stage)
        ControlList(lead, Modifier.weight(1f), isLast = actions == null, controls)
        ActionDock(actions)
      }
    }
  }
}

@Composable
private fun TitleBar(title: String, onBack: () -> Unit) {
  Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
    IconAction(JindongIcons.ChevronLeft, "Back", onBack)
    Text(
      title,
      style = JindongTheme.typography.title,
      color = JindongTheme.colors.ink,
      modifier = Modifier.semantics { heading() },
    )
  }
}

@Composable
private fun ControlList(lead: String, modifier: Modifier, isLast: Boolean, controls: @Composable ColumnScope.() -> Unit) {
  Column(
    modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(PaddingValues(20.dp, 10.dp, 20.dp, 24.dp)),
    verticalArrangement = Arrangement.spacedBy(20.dp),
  ) {
    Text(lead, style = JindongTheme.typography.body, color = JindongTheme.colors.inkSoft)
    controls()
    // Content scrolls behind the navigation bar, and its end stays above the bar.
    if (isLast) Spacer(Modifier.navigationBarsPadding())
  }
}

@Composable
private fun ActionDock(actions: (@Composable RowScope.() -> Unit)?) {
  if (actions == null) return
  Row(
    Modifier.navigationBarsPadding().fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
    horizontalArrangement = Arrangement.spacedBy(10.dp),
    content = actions,
  )
}

/** A named group of controls inside a module. */
@Composable
fun Section(title: String, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
  Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    Text(
      title,
      style = JindongTheme.typography.heading,
      color = JindongTheme.colors.ink,
      modifier = Modifier.semantics { heading() },
    )
    content()
  }
}
