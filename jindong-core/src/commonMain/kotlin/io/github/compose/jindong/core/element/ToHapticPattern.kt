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
package io.github.compose.jindong.core.element

import io.github.compose.jindong.core.InternalJindongApi
import io.github.compose.jindong.core.model.HapticPattern
import io.github.compose.jindong.core.model.checkedTimeAdd
import io.github.compose.jindong.core.model.requireIntroEndsBeforeLoop

/**
 * Compiles this complete top-level timeline into a [HapticPattern]. The core and Compose DSLs share it.
 *
 * @throws IllegalArgumentException if a [RepeatForeverElement] or an endless [PatternElement] is
 *   nested, is followed by other content, or has no duration
 */
@InternalJindongApi
public fun SequenceElement.toHapticPattern(): HapticPattern {
  children.forEach { it.rejectNestedEndless() }
  val events = collectEvents(0L)
  val durationMs = totalDurationMs(0L)
  val endless = children.firstOrNull { it.isEndless } ?: return HapticPattern(events, durationMs)

  require(endless === children.last()) {
    "RepeatForever or an endless clip plays until it is stopped, so nothing can come after it. Move the content before it"
  }
  val lapMs = endless.totalDurationMs(0L)
  require(lapMs > 0L) { "RepeatForever content must have a duration above zero. Add a delay between laps" }
  val patternLoopStartMs = (endless as? PatternElement)?.pattern?.loopStartMs ?: 0L
  val loopStartMs = checkedTimeAdd(durationMs - lapMs, patternLoopStartMs, "loop start")
  requireIntroEndsBeforeLoop(events.dropLast(endless.expandedEventCount()), loopStartMs)
  return HapticPattern(events, durationMs, loopStartMs)
}

internal val HapticElement.isEndless: Boolean
  get() = this is RepeatForeverElement || (this is PatternElement && pattern.isEndless)

private fun HapticElement.rejectNestedEndless() {
  children.forEach { child ->
    require(!child.isEndless) {
      val container = when (this) {
        is RepeatElement -> "Repeat"
        is ParallelElement -> "Parallel"
        is RepeatForeverElement -> "another RepeatForever"
        is SequenceElement -> "Sequence or RepeatWithIndex"
        else -> "another element"
      }
      "RepeatForever or an endless clip must be the last item at the top level of a pattern, not inside $container"
    }
    child.rejectNestedEndless()
  }
}
