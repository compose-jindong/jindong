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
package io.github.compose.jindong.sample.phone

import androidx.compose.runtime.Composable
import io.github.compose.jindong.core.HapticPresets
import io.github.compose.jindong.core.executor.HapticApproximationKind
import io.github.compose.jindong.core.executor.HapticPlaybackBackend
import io.github.compose.jindong.core.executor.HapticPlaybackDiagnostics
import io.github.compose.jindong.core.model.HapticPattern
import io.github.compose.jindong.rememberHapticPlaybackDiagnostics

/** What the phone does with a pattern, in one short line. The losses that a hand can feel come first. */
internal fun HapticPlaybackDiagnostics.summary(pattern: HapticPattern): String {
  val kinds = lossesOf(pattern)
  return when {
    backend == HapticPlaybackBackend.UNSUPPORTED -> "This device cannot vibrate, so watch the sand"
    backend == HapticPlaybackBackend.SILENT -> "Haptics are off in this app"
    HapticApproximationKind.AmplitudeLost in kinds -> "One strength only: this motor is on or off"
    HapticApproximationKind.CurveSampled in kinds -> "This phone plays the curve in short steps"
    HapticApproximationKind.SharpnessLost in kinds -> "This phone leaves out the sharpness"
    else -> "This motor can play every strength"
  }
}

/** Why the phone stays still, or null when it can vibrate. The settings of the phone can still mute it. */
@Composable
internal fun silenceReason(): String? = when (rememberHapticPlaybackDiagnostics(HapticPresets.Selection).backend) {
  HapticPlaybackBackend.UNSUPPORTED -> "This device cannot vibrate, so only the sand moves."
  HapticPlaybackBackend.SILENT -> "Haptics are off in this app. Turn them on in This phone."
  else -> null
}

/** Leaves out a loss that [pattern] cannot show, such as sharpness when it uses only the default. */
internal fun HapticPlaybackDiagnostics.lossesOf(pattern: HapticPattern): List<HapticApproximationKind> {
  val usesSharpness = pattern.events.any { it.sharpness != 0.5f || it.sharpnessCurve != null }
  return approximations.map { it.kind }.distinct().filter { usesSharpness || it != HapticApproximationKind.SharpnessLost }
}

/** What was lost, and what the phone does instead. */
internal val HapticApproximationKind.explanation: String
  get() = when (this) {
    HapticApproximationKind.AmplitudeLost -> "The motor only turns on and off, so every strength feels the same."
    HapticApproximationKind.SharpnessLost -> "Sharpness is left out. Strength and time stay."
    HapticApproximationKind.SharpnessQuantized -> "Sharpness becomes the closest of a few textures."
    HapticApproximationKind.CurveSampled -> "A curve plays as short steps, each with one strength."
    HapticApproximationKind.TransientShaped -> "The phone decides how long an impact lasts."
    HapticApproximationKind.OverlapMerged -> "Vibrations at the same time play as the strongest one."
    HapticApproximationKind.TimingShifted -> "Some vibrations start a few milliseconds off."
    HapticApproximationKind.DurationExtended -> "It runs a little longer."
    HapticApproximationKind.OutputInterrupted -> "A long vibration can have a short gap."
    HapticApproximationKind.BackendFallback -> "A finer way to play this was not available on this phone."
  }
