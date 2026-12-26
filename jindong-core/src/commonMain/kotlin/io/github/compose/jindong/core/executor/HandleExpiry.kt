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
package io.github.compose.jindong.core.executor

import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/**
 * Shared, pull-based expiry judgement for platform [HapticHandle]s.
 *
 * Holds the start [TimeMark] and answers whether the expected duration has elapsed, without a
 * coroutine, scope, or timer. Android uses this as a playback estimate. Core Haptics combines it
 * with advanced player completion so the logical deadline cannot truncate a native transient.
 * Silent sessions use the logical duration on both platforms.
 *
 * @param totalDurationMs Expected playback length. A non-positive value means nothing is playing, so
 *   the handle is expired from the start (an empty pattern is never active). Null never expires.
 * @param timeSource Monotonic clock; injectable so tests can advance time deterministically.
 */
internal class HandleExpiry(
  totalDurationMs: Long?,
  timeSource: TimeSource = TimeSource.Monotonic,
) {
  private val totalDuration: Duration = totalDurationMs?.coerceAtLeast(0L)?.milliseconds ?: Duration.INFINITE
  private val start: TimeMark = timeSource.markNow()

  /** True once the estimated playback window has elapsed (best-effort; ±OS scheduling jitter). */
  val isExpired: Boolean
    get() = start.elapsedNow() >= totalDuration
}
