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
package io.github.compose.jindong

import androidx.compose.runtime.Composable
import io.github.compose.jindong.animation.animateToWithHaptics
import io.github.compose.jindong.core.executor.HapticExecutor
import io.github.compose.jindong.executor.LocalHapticExecutor

/**
 * Returns the executor of the nearest [JindongProvider], for playback started from a coroutine such
 * as [animateToWithHaptics].
 *
 * The provider owns the executor and releases it when it leaves composition. Do not call
 * [HapticExecutor.release] on it. It plays one pattern at a time, so a new playback replaces the
 * current one, including playback started by [Jindong].
 */
@Composable
public fun rememberHapticExecutor(): HapticExecutor = LocalHapticExecutor.current
