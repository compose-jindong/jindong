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

import io.github.compose.jindong.core.dsl.buildHapticPattern
import io.github.compose.jindong.core.executor.HapticPlaybackBackend
import io.github.compose.jindong.core.ms
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.testTimeSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class RecordingHapticExecutorTest {
  private val tap = buildHapticPattern { haptic(50.ms) }
  private val success = buildHapticPattern {
    haptic(50.ms)
    delay(50.ms)
  }

  @Test
  fun recordsPatternsInOrderAndFinishesAtOnceByDefault() = runTest {
    val haptics = RecordingHapticExecutor()
    haptics.execute(tap)
    val handle = haptics.executeAsync(success)
    haptics.execute(tap)

    assertFalse(handle.isActive)
    assertEquals(listOf(tap, success, tap), haptics.playedPatterns)
    assertEquals(emptyList(), haptics.cancelledPatterns)
    assertEquals(0, currentTime)
  }

  @Test
  fun executeFollowsTheTestClock() = runTest {
    val haptics = RecordingHapticExecutor(finishesImmediately = false)
    haptics.execute(success)
    assertEquals(100, currentTime)
    assertEquals(emptyList(), haptics.cancelledPatterns)
  }

  @Test
  fun anEndlessPatternPlaysUntilItIsStopped() = runTest {
    val endless = buildHapticPattern { repeatForever { include(success) } }
    listOf(true, false).forEach { finishesImmediately ->
      val haptics = RecordingHapticExecutor(finishesImmediately = finishesImmediately, timeSource = testTimeSource)
      val handle = haptics.executeAsync(endless)
      advanceTimeBy(100_000)
      assertTrue(handle.isActive)
      handle.cancel()
      val job = launch { haptics.execute(endless) }
      advanceTimeBy(100_000)
      assertTrue(job.isActive)
      job.cancel()
      job.join()
      assertEquals(listOf(endless, endless), haptics.cancelledPatterns)
    }
  }

  @Test
  fun recordsCoroutineCancellation() = runTest {
    val haptics = RecordingHapticExecutor(finishesImmediately = false)
    val job = launch { haptics.execute(success) }
    advanceTimeBy(99)
    job.cancel()
    job.join()
    assertEquals(listOf(success), haptics.cancelledPatterns)
  }

  @Test
  fun aNewPlaybackReplacesTheRunningOne() = runTest {
    val haptics = RecordingHapticExecutor(finishesImmediately = false, timeSource = testTimeSource)
    val job = launch { haptics.execute(success) }
    runCurrent()
    val handle = haptics.executeAsync(tap)
    runCurrent()

    assertTrue(job.isCompleted)
    assertFalse(job.isCancelled)
    assertTrue(handle.isActive)
    assertEquals(listOf(success, tap), haptics.playedPatterns)
    assertEquals(listOf(success), haptics.cancelledPatterns)
  }

  @Test
  fun aHandleFollowsTheTimeSourceAndRecordsOnlyAnEarlyCancel() = runTest {
    val haptics = RecordingHapticExecutor(finishesImmediately = false, timeSource = testTimeSource)
    val finished = haptics.executeAsync(tap)
    advanceTimeBy(50)
    assertFalse(finished.isActive)
    finished.cancel()
    assertEquals(emptyList(), haptics.cancelledPatterns)

    haptics.executeAsync(success).cancel()
    assertEquals(listOf(success), haptics.cancelledPatterns)
  }

  @Test
  fun releaseCancelsPlaybackAndKeepsTheRecords() = runTest {
    val haptics = RecordingHapticExecutor(finishesImmediately = false, timeSource = testTimeSource)
    haptics.executeAsync(tap)
    haptics.release()
    assertEquals(listOf(tap), haptics.playedPatterns)
    assertEquals(listOf(tap), haptics.cancelledPatterns)
  }

  @Test
  fun anUnsupportedDeviceFinishesAtOnceButStillRecords() = runTest {
    val haptics = RecordingHapticExecutor(isSupported = false, finishesImmediately = false)
    haptics.execute(success)
    assertEquals(0, currentTime)
    assertEquals(listOf(success), haptics.playedPatterns)
    assertFalse(haptics.hasAmplitudeControl)
    assertEquals(HapticPlaybackBackend.UNSUPPORTED, haptics.diagnose(success).backend)
  }
}
