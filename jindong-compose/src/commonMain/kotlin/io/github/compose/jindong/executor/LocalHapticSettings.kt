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
@file:OptIn(InternalJindongApi::class)

package io.github.compose.jindong.executor

import androidx.compose.runtime.compositionLocalOf
import io.github.compose.jindong.core.InternalJindongApi
import io.github.compose.jindong.core.executor.HapticSettings

/** Settings of the nearest provider. Not static, so that a change recomposes only its readers. */
internal val LocalHapticSettings = compositionLocalOf { HapticSettings() }
