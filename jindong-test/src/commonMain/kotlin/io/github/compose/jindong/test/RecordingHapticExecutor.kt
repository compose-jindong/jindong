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
package io.github.compose.jindong.test

import io.github.compose.jindong.core.executor.HapticExecutor
import io.github.compose.jindong.core.executor.HapticHandle
import io.github.compose.jindong.core.model.HapticPattern
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.selects.select
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/**
 * A [HapticExecutor] that records patterns instead of vibrating.
 *
 * Like a device, it plays one pattern at a time: a new playback cancels the running one.
 *
 * @param isSupported Whether the fake device has haptics. If false, playback finishes at once, but
 *   the requested patterns are still recorded
 * @param hasAmplitudeControl Whether the fake device renders intermediate intensities
 * @param finishesImmediately If true, a finite playback finishes at once and is never cancelled. If false, it
 *   takes [HapticPattern.durationMs]. [execute] waits with a coroutine delay, so it follows the test
 *   clock of `runTest` or `runComposeUiTest`. An endless pattern always plays until it is stopped
 * @param timeSource Clock for the handles of [executeAsync] when [finishesImmediately] is false. In
 *   `runTest`, pass `testTimeSource`
 */
public class RecordingHapticExecutor(
  override val isSupported: Boolean = true,
  override val hasAmplitudeControl: Boolean = isSupported,
  finishesImmediately: Boolean = true,
  private val timeSource: TimeSource = TimeSource.Monotonic,
) : HapticExecutor {
  private val takesTime = isSupported && !finishesImmediately
  private val played = MutableStateFlow(emptyList<HapticPattern>())
  private val cancelled = MutableStateFlow(emptyList<HapticPattern>())
  private val current = MutableStateFlow<Playback?>(null)

  /** Every pattern that was started, in order. */
  public val playedPatterns: List<HapticPattern> get() = played.value

  /** Every pattern that was cancelled or replaced before it finished, in order. */
  public val cancelledPatterns: List<HapticPattern> get() = cancelled.value

  override suspend fun execute(pattern: HapticPattern) {
    currentCoroutineContext().ensureActive()
    val duration = pattern.playbackDuration()
    val playback = start(Playback(pattern))
    try {
      if (duration > Duration.ZERO) awaitEnd(playback, duration)
      playback.ended.complete(Unit)
    } catch (cancellation: CancellationException) {
      playback.cancel()
      throw cancellation
    }
  }

  override fun executeAsync(pattern: HapticPattern): HapticHandle = start(Playback(pattern, end = timeSource.markNow() + pattern.playbackDuration()))

  /** Cancels the running playback. The records stay available. */
  override fun release() {
    current.getAndUpdate { null }?.cancel()
  }

  // Not withTimeout: Compose 1.10 runs delay on the iOS test clock, but timeouts in real time.
  private suspend fun awaitEnd(playback: Playback, duration: Duration) = coroutineScope {
    val timer = launch { delay(duration) }
    select {
      timer.onJoin { }
      playback.ended.onAwait { }
    }
    timer.cancel()
  }

  private fun HapticPattern.playbackDuration(): Duration = when {
    !isSupported -> Duration.ZERO
    isEndless -> Duration.INFINITE
    takesTime -> durationMs.milliseconds
    else -> Duration.ZERO
  }

  private fun start(playback: Playback): Playback {
    current.getAndUpdate { playback }?.cancel()
    played.update { it + playback.pattern }
    return playback
  }

  /** [end] is null while [execute] waits, because the test clock that ends it is not readable here. */
  private inner class Playback(val pattern: HapticPattern, private val end: TimeMark? = null) : HapticHandle {
    val ended = CompletableDeferred<Unit>()

    override val isActive: Boolean
      get() = !ended.isCompleted && end?.hasPassedNow() != true

    override fun cancel() {
      if (isActive && ended.complete(Unit)) cancelled.update { it + pattern }
    }
  }
}
