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
package io.github.compose.jindong.core.model

/**
 * An immutable compiled timeline. [durationMs] includes leading and trailing silence.
 *
 * Events-only construction defaults to the latest event end. Builders pass the complete timeline
 * duration. Equality includes events, duration, and loop start, so silence changes invalidate Compose keys.
 *
 * A pattern with a [loopStartMs] is endless: it plays once from the start, then repeats the part from
 * [loopStartMs] to [durationMs] until it is stopped. Its [durationMs] is the length of one pass: the
 * intro and one lap. A transient exactly at [loopStartMs] belongs to the loop.
 *
 * @property loopStartMs Where each lap starts, or null for a pattern that ends. It must be before
 *   [durationMs], and no event may cross it. `copy(loopStartMs = null)` returns a single pass.
 */
public class HapticPattern(
  events: List<ScheduledHapticEvent>,
  public val durationMs: Long = events.eventSpanMs(),
  public val loopStartMs: Long? = null,
) {
  init {
    checkedEventCount(events.size.toLong(), "pattern")
    events.controlPointCount()
  }

  public val events: List<ScheduledHapticEvent> = object : AbstractList<ScheduledHapticEvent>() {
    private val snapshot = events.toList()
    override val size: Int get() = snapshot.size
    override fun get(index: Int): ScheduledHapticEvent = snapshot[index]
  }

  /** Whether this pattern plays until it is stopped. */
  public val isEndless: Boolean get() = loopStartMs != null

  init {
    require(durationMs >= this.events.eventSpanMs()) {
      "durationMs must be non-negative and cover every event end, was $durationMs"
    }
    if (loopStartMs != null) {
      require(loopStartMs in 0L until durationMs) {
        "loopStartMs must be non-negative and before durationMs $durationMs, was $loopStartMs"
      }
      require(events.none { it.startTimeMs < loopStartMs && it.startTimeMs + it.durationMs > loopStartMs }) {
        "No event can cross loopStartMs $loopStartMs"
      }
    }
  }

  public fun copy(
    events: List<ScheduledHapticEvent> = this.events,
    durationMs: Long = this.durationMs,
    loopStartMs: Long? = this.loopStartMs,
  ): HapticPattern = HapticPattern(events, durationMs, loopStartMs)

  public operator fun component1(): List<ScheduledHapticEvent> = events

  public operator fun component2(): Long = durationMs

  override fun equals(other: Any?): Boolean = other is HapticPattern &&
    events == other.events && durationMs == other.durationMs && loopStartMs == other.loopStartMs

  override fun hashCode(): Int = 31 * (31 * events.hashCode() + durationMs.hashCode()) + loopStartMs.hashCode()

  override fun toString(): String = "HapticPattern(events=$events, durationMs=$durationMs, loopStartMs=$loopStartMs)"

  public companion object {
    public val Empty: HapticPattern = HapticPattern(emptyList())
  }
}
