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
package io.github.compose.jindong.executor

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import io.github.compose.jindong.core.InternalJindongApi
import io.github.compose.jindong.core.executor.HapticExecutor

/**
 * Plays every pattern in [content] with [executor], also inside a nested `JindongProvider`, which
 * would otherwise create a platform executor. The caller keeps ownership: providers do not release it.
 */
@InternalJindongApi
@Composable
public fun OverrideHapticExecutor(executor: HapticExecutor, content: @Composable () -> Unit) {
  val borrowed = remember(executor) { BorrowedHapticExecutor(executor) }
  CompositionLocalProvider(
    LocalHapticExecutor provides borrowed,
    LocalHapticExecutorOverride provides borrowed,
    content = content,
  )
}

private class BorrowedHapticExecutor(owner: HapticExecutor) : HapticExecutor by owner {
  override fun release() = Unit
}
