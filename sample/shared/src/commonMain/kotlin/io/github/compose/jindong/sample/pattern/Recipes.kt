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
package io.github.compose.jindong.sample.pattern

import androidx.compose.runtime.Immutable
import io.github.compose.jindong.sample.pattern.Step.Buzz
import io.github.compose.jindong.sample.pattern.Step.Fade
import io.github.compose.jindong.sample.pattern.Step.Forever
import io.github.compose.jindong.sample.pattern.Step.Pause
import io.github.compose.jindong.sample.pattern.Step.Repeat
import io.github.compose.jindong.sample.pattern.Step.Swell
import io.github.compose.jindong.sample.pattern.Step.Tap

/** A pattern to start from, named after the moment it is for. */
@Immutable
data class Recipe(val name: String, val moment: String, val score: Score)

val recipes: List<Recipe> = listOf(
  Recipe("Success", "A payment, a form, an upload", Score(Buzz(50, 0.5f), Pause(50), Buzz(100, 0.75f))),
  Recipe("Error", "A wrong password, a failed payment", Score(Repeat(3, listOf(Buzz(45, 1f), Pause(60))))),
  Recipe("Warning", "Before something is deleted", Score(Repeat(2, listOf(Swell(140, 50, 0.75f), Pause(90))))),
  Recipe("Tap", "A button, a tab, a key", Score(Buzz(20, 0.5f))),
  Recipe("Switch", "On, off, and in between", Score(Tap(0.4f, 0.8f), Pause(60), Tap(0.9f, 0.4f))),
  Recipe("Fade out", "A drawer that closes, a sound that ends", Score(Fade(5, 60, 0.2f, 50))),
  Recipe("Heartbeat", "A workout, a breathing guide", Score(Repeat(2, listOf(Buzz(60, 0.9f), Pause(80), Buzz(50, 0.4f), Pause(320))))),
  Recipe("Countdown", "Three, two, one, go", Score(Repeat(3, listOf(Buzz(40, 0.5f), Pause(260))), Buzz(250, 1f))),
  Recipe(
    "Celebration",
    "A level, a streak, a goal",
    Score(Repeat(3, listOf(Tap(0.75f, 0.9f), Pause(80))), Swell(300, 80, 0.8f)),
  ),
  Recipe("Incoming call", "Rings until you answer", Score(Forever(listOf(Buzz(400, 1f), Pause(600))))),
)
