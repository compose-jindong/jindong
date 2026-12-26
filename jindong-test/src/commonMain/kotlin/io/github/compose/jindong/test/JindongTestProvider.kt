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
package io.github.compose.jindong.test

import androidx.compose.runtime.Composable
import io.github.compose.jindong.core.InternalJindongApi
import io.github.compose.jindong.core.executor.HapticExecutor
import io.github.compose.jindong.executor.OverrideHapticExecutor

/**
 * Plays the haptics in [content] with [executor] instead of the device.
 *
 * It also takes over every `JindongProvider` inside [content], so you can test an app that wraps its
 * own content. Patterns played with `HapticManager`, `play()`, or `playAsync()` do not pass through a
 * provider and are not affected.
 *
 * ```
 * val haptics = RecordingHapticExecutor()
 * setContent {
 *     JindongTestProvider(haptics) { CheckoutScreen() }
 * }
 * onNodeWithText("Pay").performClick()
 * assertEquals(listOf(paymentAccepted), haptics.playedPatterns)
 * ```
 *
 * @param executor Usually a [RecordingHapticExecutor]. It is never released, so you can read it
 *   after the content leaves the composition
 * @param content The content under test
 */
@OptIn(InternalJindongApi::class)
@Composable
public fun JindongTestProvider(
  executor: HapticExecutor,
  content: @Composable () -> Unit,
) {
  OverrideHapticExecutor(executor, content)
}
