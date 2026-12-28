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

import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.window.ComposeUIViewController

/** @param onFirstWave receives the left, top, width, and height of the first wave in points */
fun MainViewController(onFirstWave: (Double, Double, Double, Double) -> Unit) = ComposeUIViewController {
  val density = LocalDensity.current.density.toDouble()
  SampleApp(onFirstWave = { onFirstWave(it.left / density, it.top / density, it.width / density, it.height / density) })
}
