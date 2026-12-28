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

import platform.darwin.DISPATCH_TIME_NOW
import platform.darwin.NSEC_PER_MSEC
import platform.darwin.dispatch_after
import platform.darwin.dispatch_get_global_queue
import platform.darwin.dispatch_time
import platform.posix.QOS_CLASS_UTILITY

/**
 * About as long as Core Haptics waits when it stops an idle engine by itself. A playback that has to start
 * the engine is late, so taps a few seconds apart must find it running.
 */
internal const val ENGINE_IDLE_STOP_DELAY_MS: Long = 120_000L

internal fun dispatchAfter(delayMs: Long, action: () -> Unit) {
  // Clamped because a pattern's length is unbounded and an overflow would run the action at once.
  val delayNs = delayMs.coerceIn(0L, Long.MAX_VALUE / NSEC_PER_MSEC.toLong()) * NSEC_PER_MSEC.toLong()
  dispatch_after(
    dispatch_time(DISPATCH_TIME_NOW, delayNs),
    dispatch_get_global_queue(QOS_CLASS_UTILITY.toLong(), 0u),
    action,
  )
}
