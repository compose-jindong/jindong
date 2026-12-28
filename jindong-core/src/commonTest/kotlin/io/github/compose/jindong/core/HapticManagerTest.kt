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
package io.github.compose.jindong.core

import io.github.compose.jindong.core.dsl.buildHapticPattern
import io.github.compose.jindong.core.executor.HapticExecutor
import io.github.compose.jindong.core.executor.HapticHandle
import io.github.compose.jindong.core.executor.NativePlayback
import io.github.compose.jindong.core.executor.NativePlaybackCompletion
import io.github.compose.jindong.core.executor.PlaybackSessions
import io.github.compose.jindong.core.fake.FakeHapticExecutor
import io.github.compose.jindong.core.fake.MotorHapticExecutor
import io.github.compose.jindong.core.model.HapticIntensity
import io.github.compose.jindong.core.model.HapticPattern
import io.kotest.assertions.assertSoftly
import io.kotest.assertions.throwables.shouldNotThrowAny
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.testTimeSource
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TestTimeSource

@OptIn(ExperimentalCoroutinesApi::class)
class HapticManagerTest :
  FunSpec({
    lateinit var fakeExecutor: FakeHapticExecutor

    beforeEach {
      fakeExecutor = FakeHapticExecutor()
      HapticManager.initializeExecutor(fakeExecutor)
    }

    // With a clock that stands still, a handle stays active until something cancels it, on a slow machine too.
    fun playUntilCancelled() {
      fakeExecutor = FakeHapticExecutor(timeSource = TestTimeSource())
      HapticManager.initializeExecutor(fakeExecutor)
    }

    afterEach {
      HapticManager.release()
      HapticManager.isEnabled = true
      HapticManager.intensityScale = 1f
    }

    test("isSupported should return true when executor supports haptics") {
      HapticManager.isSupported shouldBe true
    }

    test("isSupported should return false when executor does not support haptics") {
      HapticManager.initializeExecutor(FakeHapticExecutor(isSupported = false))

      HapticManager.isSupported shouldBe false
    }

    test("execute should play pattern through the handle path and wait for completion") {
      runTest {
        // execute() drives playback via executeAsync so the in-flight vibration stays reachable via
        // currentHandle; it still suspends until the handle's playback window elapses.
        val playbackMs = 10L
        val timedExecutor = FakeHapticExecutor(
          playbackDuration = playbackMs.milliseconds,
          timeSource = testTimeSource,
        )
        HapticManager.initializeExecutor(timedExecutor)
        val pattern = buildHapticPattern { haptic(100.ms) }

        val before = testScheduler.currentTime
        HapticManager.execute(pattern)
        val elapsed = testScheduler.currentTime - before

        assertSoftly {
          timedExecutor.asyncExecutedPatterns shouldHaveSize 1
          timedExecutor.asyncExecutedPatterns[0] shouldBe pattern
          // Suspended for the whole playback window (poll granularity may round up the final step).
          (elapsed >= playbackMs) shouldBe true
        }
      }
    }

    test("execute should handle empty pattern") {
      runTest {
        val timedExecutor = FakeHapticExecutor(
          playbackDuration = 0.milliseconds,
          timeSource = testTimeSource,
        )
        HapticManager.initializeExecutor(timedExecutor)
        val emptyPattern = buildHapticPattern { }

        shouldNotThrowAny {
          HapticManager.execute(emptyPattern)
        }

        assertSoftly {
          timedExecutor.asyncExecutedPatterns shouldHaveSize 1
          timedExecutor.asyncExecutedPatterns[0].events.shouldBeEmpty()
        }
      }
    }

    test("suspending execute calls remain serialized") {
      runTest {
        val executor = FakeHapticExecutor(playbackDuration = 100.milliseconds, timeSource = testTimeSource)
        HapticManager.initializeExecutor(executor)
        val pattern = buildHapticPattern { haptic(100.ms) }
        val first = launch { HapticManager.execute(pattern) }
        val second = launch { HapticManager.execute(pattern) }
        advanceTimeBy(50)
        executor.asyncExecutedPatterns shouldHaveSize 1
        first.join()
        second.join()
        executor.asyncExecutedPatterns shouldHaveSize 2
      }
    }

    test("executeAsync should execute pattern and return handle") {
      playUntilCancelled()
      val pattern = buildHapticPattern {
        haptic(100.ms, HapticIntensity.STRONG)
      }

      val handle = HapticManager.executeAsync(pattern)

      assertSoftly {
        fakeExecutor.asyncExecutedPatterns shouldHaveSize 1
        fakeExecutor.asyncExecutedPatterns[0] shouldBe pattern
        handle.isActive shouldBe true
      }
    }

    test("executeAsync should cancel previous handle when executing new pattern") {
      playUntilCancelled()
      val pattern1 = buildHapticPattern { haptic(100.ms) }
      val pattern2 = buildHapticPattern { haptic(200.ms) }

      val handle1 = HapticManager.executeAsync(pattern1)
      HapticManager.executeAsync(pattern2)

      assertSoftly {
        fakeExecutor.asyncExecutedPatterns shouldHaveSize 2
        handle1.isActive shouldBe false
      }
    }

    test("executeAsync should cancel an execute() playback that is still in flight") {
      // Regression: while execute() is mid-playback, an executeAsync must find and cancel the
      // in-flight handle (the two share currentHandle) instead of firing a second overlapping
      // vibration. Reverting execute() to clear currentHandle before playback makes this RED.
      runTest {
        // Long window so the execute() playback is still active when executeAsync lands.
        val timedExecutor = FakeHapticExecutor(
          playbackDuration = 1_000.milliseconds,
          timeSource = testTimeSource,
        )
        HapticManager.initializeExecutor(timedExecutor)

        val longPattern = buildHapticPattern { haptic(500.ms) }
        val otherPattern = buildHapticPattern { haptic(100.ms) }

        // Start the suspending execute() in the background; let it install its handle and begin its
        // await, then interleave the async call while it is provably still in flight.
        val executeJob = launch { HapticManager.execute(longPattern) }
        advanceTimeBy(10)
        val executeHandle = timedExecutor.issuedHandles.single()
        executeHandle.isActive shouldBe true

        val asyncHandle = HapticManager.executeAsync(otherPattern)

        assertSoftly {
          // The in-flight execute() playback was cancelled, not left overlapping.
          executeHandle.cancelled shouldBe true
          executeHandle.isActive shouldBe false
          // Both playbacks reached the executor; only the async one is still live.
          timedExecutor.asyncExecutedPatterns shouldBe listOf(longPattern, otherPattern)
          asyncHandle.isActive shouldBe true
        }

        // execute()'s cleanup unwinds once its handle is cancelled; it must not cancel the newer
        // async handle that took over the currentHandle slot.
        executeJob.join()
        asyncHandle.isActive shouldBe true
      }
    }

    test("cancel should cancel current execution") {
      playUntilCancelled()
      val pattern = buildHapticPattern { haptic(100.ms) }
      val handle = HapticManager.executeAsync(pattern)

      HapticManager.cancel()

      handle.isActive shouldBe false
    }

    test("cancel should not throw when no active execution exists") {
      shouldNotThrowAny {
        HapticManager.cancel()
      }
    }

    test("release should release executor resources") {
      HapticManager.release()

      fakeExecutor.releaseCalled shouldBe true
    }

    test("release should cancel active execution") {
      playUntilCancelled()
      val pattern = buildHapticPattern { haptic(100.ms) }
      val handle = HapticManager.executeAsync(pattern)

      HapticManager.release()

      assertSoftly {
        handle.isActive shouldBe false
        fakeExecutor.releaseCalled shouldBe true
      }
    }

    test("should allow reuse after release") {
      val firstExecutor = FakeHapticExecutor()
      HapticManager.initializeExecutor(firstExecutor)
      HapticManager.release()

      val secondExecutor = FakeHapticExecutor()
      HapticManager.initializeExecutor(secondExecutor)
      val pattern = buildHapticPattern { haptic(100.ms) }
      HapticManager.executeAsync(pattern)

      assertSoftly {
        firstExecutor.releaseCalled shouldBe true
        firstExecutor.asyncExecutedPatterns.shouldBeEmpty()
        secondExecutor.asyncExecutedPatterns shouldHaveSize 1
      }
    }
    test("manager suspend playback propagates asynchronous native failures after the logical deadline") {
      runTest {
        val sessions = PlaybackSessions(testTimeSource)
        val completion = NativePlaybackCompletion(1)
        HapticManager.initializeExecutor(object : HapticExecutor by fakeExecutor {
          override fun executeAsync(pattern: HapticPattern): HapticHandle = sessions.start { NativePlayback(20, completion) }
          override fun release() = sessions.release { }
        })
        val result = async { runCatching { HapticManager.execute(HapticPattern.Empty) } }
        runCurrent()
        advanceTimeBy(30)
        result.isCompleted shouldBe false
        val failure = IllegalStateException("native callback failed")
        completion.completePlayer(0, failure)
        result.await().exceptionOrNull() shouldBe failure
      }
    }

    test("manager async handles expose native failures after cancellation and custom handles default to null") {
      val sessions = PlaybackSessions()
      val completion = NativePlaybackCompletion(1)
      HapticManager.initializeExecutor(object : HapticExecutor by fakeExecutor {
        override fun executeAsync(pattern: HapticPattern): HapticHandle = sessions.start { NativePlayback(0, completion) }
        override fun release() = sessions.release { }
      })
      val handle = HapticManager.executeAsync(HapticPattern.Empty)
      val failure = IllegalStateException("native callback failed")
      completion.completePlayer(0, failure)
      handle.isActive shouldBe false
      handle.failure shouldBe failure
      handle.cancel()
      handle.failure shouldBe failure
      fakeExecutor.executeAsync(HapticPattern.Empty).failure shouldBe null
    }

    test("manager preserves native failure when cleanup fails and clears the handle") {
      playUntilCancelled()
      runTest {
        val failure = IllegalStateException("native playback failed")
        val handle = CleanupFailingHandle(isActive = false, failure = failure)
        HapticManager.initializeExecutor(executorWithFirstHandle(fakeExecutor, handle))
        shouldThrow<IllegalStateException> { HapticManager.execute(HapticPattern.Empty) } shouldBe failure
        failure.suppressedExceptions shouldBe listOf(handle.cleanupFailure)
        HapticManager.executeAsync(HapticPattern.Empty).isActive shouldBe true
        handle.cancellations shouldBe 1
      }
    }

    test("manager preserves coroutine cancellation when cleanup fails and clears the handle") {
      playUntilCancelled()
      runTest {
        val handle = CleanupFailingHandle()
        HapticManager.initializeExecutor(executorWithFirstHandle(fakeExecutor, handle))
        var observed: Throwable? = null
        val job = launch(start = CoroutineStart.UNDISPATCHED) {
          try {
            HapticManager.execute(HapticPattern.Empty)
          } catch (failure: Throwable) {
            observed = failure
            throw failure
          }
        }
        job.cancel()
        job.join()
        (observed is CancellationException) shouldBe true
        observed!!.suppressedExceptions shouldBe listOf(handle.cleanupFailure)
        HapticManager.executeAsync(HapticPattern.Empty).isActive shouldBe true
        handle.cancellations shouldBe 1
      }
    }

    test("manager reports cleanup failure after normal completion and clears the handle") {
      playUntilCancelled()
      runTest {
        val handle = CleanupFailingHandle(isActive = false)
        HapticManager.initializeExecutor(executorWithFirstHandle(fakeExecutor, handle))
        shouldThrow<IllegalStateException> { HapticManager.execute(HapticPattern.Empty) } shouldBe handle.cleanupFailure
        HapticManager.executeAsync(HapticPattern.Empty).isActive shouldBe true
        handle.cancellations shouldBe 1
      }
    }

    test("disabling stops the current playback and execute keeps its timing") {
      runTest {
        val motor = MotorHapticExecutor(testTimeSource)
        HapticManager.initializeExecutor(motor, testTimeSource)
        val pattern = buildHapticPattern { haptic(100.ms) }
        val job = launch { HapticManager.execute(pattern) }
        advanceTimeBy(30)
        motor.isVibrating shouldBe true

        HapticManager.isEnabled = false
        motor.isVibrating shouldBe false
        job.join()
        testScheduler.currentTime shouldBe 100L

        HapticManager.execute(pattern)
        testScheduler.currentTime shouldBe 200L
        motor.played shouldHaveSize 1

        HapticManager.isEnabled = true
        motor.played shouldHaveSize 1
        motor.releases shouldBe 0
      }
    }

    test("cancel ends a disabled playback") {
      HapticManager.isEnabled = false
      val handle = HapticManager.executeAsync(buildHapticPattern { haptic(10_000.ms) })
      handle.isActive shouldBe true
      HapticManager.cancel()
      handle.isActive shouldBe false
      fakeExecutor.asyncExecutedPatterns.shouldBeEmpty()
    }

    test("the intensity scale applies from the next playback") {
      playUntilCancelled()
      val pattern = buildHapticPattern { haptic(100.ms, HapticIntensity.HIGH) }
      val handle = HapticManager.executeAsync(pattern)
      HapticManager.intensityScale = 0.5f
      handle.isActive shouldBe true
      fakeExecutor.asyncExecutedPatterns shouldBe listOf(pattern)
      HapticManager.executeAsync(pattern)
      fakeExecutor.asyncExecutedPatterns.last().events.single().intensity.value shouldBe 0.5f
    }

    test("release keeps the settings") {
      HapticManager.isEnabled = false
      HapticManager.intensityScale = 0.5f
      HapticManager.release()
      HapticManager.isEnabled shouldBe false
      HapticManager.intensityScale shouldBe 0.5f

      val next = FakeHapticExecutor()
      HapticManager.initializeExecutor(next)
      HapticManager.executeAsync(buildHapticPattern { haptic(100.ms) })
      next.asyncExecutedPatterns.shouldBeEmpty()
    }

    test("an invalid scale is rejected and leaves the setting unchanged") {
      listOf(-0.1f, 1.1f, Float.NaN).forEach { scale ->
        shouldThrow<IllegalArgumentException> { HapticManager.intensityScale = scale }
      }
      HapticManager.intensityScale shouldBe 1f
    }

    test("manager cancel clears the handle even when native cancellation fails") {
      playUntilCancelled()
      val handle = CleanupFailingHandle()
      HapticManager.initializeExecutor(executorWithFirstHandle(fakeExecutor, handle))
      HapticManager.executeAsync(HapticPattern.Empty)
      shouldThrow<IllegalStateException> { HapticManager.cancel() } shouldBe handle.cleanupFailure
      HapticManager.executeAsync(HapticPattern.Empty).isActive shouldBe true
      handle.cancellations shouldBe 1
    }

    test("a later execute takes over an endless one instead of waiting for it") {
      runTest {
        val executor = FakeHapticExecutor(playbackDuration = Duration.INFINITE, timeSource = testTimeSource)
        HapticManager.initializeExecutor(executor)
        val endless = buildHapticPattern { repeatForever { haptic(100.ms) } }
        val first = launch { HapticManager.execute(endless) }
        advanceTimeBy(60_000)
        first.isActive shouldBe true
        val second = launch { HapticManager.execute(buildHapticPattern { haptic(100.ms) }) }
        advanceTimeBy(100)
        executor.asyncExecutedPatterns shouldHaveSize 2
        first.isCompleted shouldBe true
        executor.issuedHandles[0].cancelled shouldBe true
        executor.issuedHandles[1].cancelled shouldBe false
        second.cancel()
        second.join()
      }
    }

    test("every way of stopping ends an endless execute") {
      val endless = buildHapticPattern { repeatForever { haptic(100.ms) } }
      val stopActions = listOf<() -> Unit>(
        { HapticManager.cancel() },
        { HapticManager.release() },
        { HapticManager.executeAsync(endless) },
      )
      for (stop in stopActions) {
        runTest {
          val executor = FakeHapticExecutor(playbackDuration = Duration.INFINITE, timeSource = testTimeSource)
          HapticManager.initializeExecutor(executor)
          val job = launch { HapticManager.execute(endless) }
          advanceTimeBy(1_000)
          stop()
          executor.issuedHandles[0].cancelled shouldBe true
          job.join()
          HapticManager.release()
        }
      }
    }

    test("cancelling the caller stops an endless execute") {
      runTest {
        val executor = FakeHapticExecutor(playbackDuration = Duration.INFINITE, timeSource = testTimeSource)
        HapticManager.initializeExecutor(executor)
        val job = launch { HapticManager.execute(buildHapticPattern { repeatForever { haptic(100.ms) } }) }
        advanceTimeBy(1_000)
        job.cancel()
        job.join()
        executor.issuedHandles.single().cancelled shouldBe true
      }
    }
  })

private class CleanupFailingHandle(
  override var isActive: Boolean = true,
  override val failure: Throwable? = null,
) : HapticHandle {
  val cleanupFailure = IllegalStateException("native cancellation failed")
  var cancellations = 0
  override fun cancel() {
    cancellations++
    isActive = false
    throw cleanupFailure
  }
}

private fun executorWithFirstHandle(delegate: HapticExecutor, first: HapticHandle): HapticExecutor = object : HapticExecutor by delegate {
  private var started = false
  override fun executeAsync(pattern: HapticPattern): HapticHandle = if (started) {
    delegate.executeAsync(pattern)
  } else {
    started = true
    first
  }
}
