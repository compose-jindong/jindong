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
import androidx.compose.ui.Modifier
import io.github.compose.jindong.core.model.HapticPattern
import io.github.compose.jindong.rememberHapticPlaybackDiagnostics
import io.github.compose.jindong.sample.components.FeelButton
import io.github.compose.jindong.sample.phone.summary

/** Plays [pattern], and says what this phone makes of it. A pattern that repeats turns it into a stop button. */
@Composable
fun PatternButton(pattern: HapticPattern, feel: Feel, modifier: Modifier = Modifier) {
  FeelButton(
    title = "Feel it",
    caption = rememberHapticPlaybackDiagnostics(pattern).summary(pattern),
    canStop = pattern.isEndless && feel.playhead.isPlaying,
    onPress = { feel.toggle(pattern) },
    modifier = modifier,
  )
}
