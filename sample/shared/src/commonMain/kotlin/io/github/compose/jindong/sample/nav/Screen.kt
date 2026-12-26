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
package io.github.compose.jindong.sample.nav

/** Destinations of the sample. [Home] links to every other screen. */
enum class Screen(val title: String, val summary: String) {
  Home("Jindong Lab", ""),
  Single("Single haptic", "Set the length and strength of one vibration"),
  Intensity("Intensity", "Compare four strengths, or pick your own"),
  Preset("Presets", "Ready-made feedback, one tap each"),
  Realtime("Realtime", "The vibration follows your finger"),
  Timing("Timing", "Build a rhythm from taps and pauses"),
  Repeat("Repeat", "Play one unit again, or ring until stopped"),
  RepeatIndex("Repeat with index", "Make each pass stronger or weaker"),
  Algebra("Pattern algebra", "Scale, stretch, reverse, or repeat a pattern"),
  Reactive("Reactive", "Change a value and feel it, without a play button"),
  Animation("Animation", "A spring that you can feel"),
}

/** Screens under one heading on [Screen.Home]. */
enum class ScreenGroup(val title: String, val screens: List<Screen>) {
  Feel("Feel", listOf(Screen.Single, Screen.Intensity, Screen.Preset, Screen.Realtime)),
  Compose("Compose", listOf(Screen.Timing, Screen.Repeat, Screen.RepeatIndex, Screen.Algebra)),
  React("React", listOf(Screen.Reactive, Screen.Animation)),
}
