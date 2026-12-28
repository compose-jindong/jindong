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
package io.github.compose.jindong.sample

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeUIViewController
import kotlinx.coroutines.delay
import platform.UIKit.UIAccessibilityIsReduceMotionEnabled

/** Corner radius of the logo on the launch screen, as a part of its size. It is the one of the app icon. */
private const val ICON_CORNER = 116f / 512f

/** iOS fades from the launch screen to the app for about this long, and does not tell when it is over. */
private const val LAUNCH_FADE_MS = 300L

// Not opaque, so that the launch picture behind it shows until the first frame.
@OptIn(ExperimentalComposeUiApi::class)
fun MainViewController() = ComposeUIViewController(configure = { opaque = false }) {
  var isLaunchScreenGone by remember { mutableStateOf(false) }
  LaunchedEffect(Unit) {
    delay(LAUNCH_FADE_MS)
    isLaunchScreenGone = true
  }
  SampleApp(isLaunchScreenGone, ICON_CORNER, opensWithMotion = !UIAccessibilityIsReduceMotionEnabled())
}
