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
package io.github.compose.jindong.dsl

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ComposeNode
import io.github.compose.jindong.JindongScope
import io.github.compose.jindong.compose.JindongApplier
import io.github.compose.jindong.core.element.RepeatForeverElement

/**
 * Repeats the content until playback stops.
 *
 * Playback stops when [io.github.compose.jindong.Jindong] leaves the composition, when a key changes,
 * or when other playback on the same executor replaces it.
 *
 * ```
 * if (ringing) {
 *     Jindong(Unit, playOnInitialComposition = true) {
 *         Haptic(100.ms)   // intro, plays once
 *         RepeatForever {
 *             Haptic(400.ms)
 *             Delay(600.ms)
 *         }
 *     }
 * }
 * ```
 *
 * It must be the last item at the top level of the pattern, so it cannot be inside [Repeat],
 * [RepeatWithIndex], [Sequence], [Parallel], or another [RepeatForever]. The content must have a
 * duration above zero. An intro cannot end with a [Transient]; put a [Delay] of at least 1 ms after it.
 * Breaking a rule throws [IllegalArgumentException] when the pattern is compiled.
 *
 * @param content The pattern that forms one lap
 */
@Composable
fun JindongScope.RepeatForever(content: @Composable JindongScope.() -> Unit) {
  ComposeNode<RepeatForeverElement, JindongApplier>(
    factory = { RepeatForeverElement() },
    update = { },
    content = { content() },
  )
}
