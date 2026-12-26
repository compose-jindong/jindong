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
@file:OptIn(ExperimentalForeignApi::class, ExperimentalCoroutinesApi::class)

package io.github.compose.jindong.core.executor

import io.github.compose.jindong.core.HapticManager
import io.github.compose.jindong.core.model.HapticIntensity
import io.github.compose.jindong.core.model.HapticPattern
import io.github.compose.jindong.core.model.ScheduledHapticEvent
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.testTimeSource
import platform.CoreHaptics.CHHapticPattern
import platform.CoreHaptics.CHHapticPatternKeyPattern
import platform.darwin.DISPATCH_TIME_NOW
import platform.darwin.NSEC_PER_SEC
import platform.darwin.dispatch_semaphore_create
import platform.darwin.dispatch_semaphore_signal
import platform.darwin.dispatch_semaphore_wait
import platform.darwin.dispatch_time
import kotlin.concurrent.Volatile
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TestTimeSource
import kotlin.time.TimeSource

class IosEngineStartTest :
  FunSpec({
    test("no call waits while the engine start blocks") {
      val driver = StartDriver()
      val entered = Signal()
      val allowStart = Signal()
      val disposed = Signal()
      var isBlocked by Flag()
      driver.duringStart = {
        isBlocked = true
        entered.send()
        allowStart.await()
        isBlocked = false
      }
      driver.duringDispose = { disposed.send() }
      HapticManager.initializeExecutor(DefaultIosHapticExecutor(driver = driver))

      val first = HapticManager.executeAsync(pulses(1))
      entered.await() shouldBe true
      val second = HapticManager.executeAsync(pulses(2))
      first.isActive shouldBe false
      second.isActive shouldBe true
      HapticManager.cancel()
      second.isActive shouldBe false
      HapticManager.executeAsync(pulses(3))
      HapticManager.release()
      isBlocked shouldBe true

      allowStart.send()
      disposed.await() shouldBe true
      driver.engines.single().played shouldBe emptyList()
      driver.engines.single().disposals shouldBe 1
    }

    test("a playback cancelled before the engine is ready never vibrates and the engine is reused") {
      val fixture = StartFixture()
      val cancelled = fixture.executor.executeAsync(pulses(1))
      cancelled.isActive shouldBe true
      cancelled.cancel()
      cancelled.isActive shouldBe false
      fixture.runStarts()
      fixture.engine.played shouldBe emptyList()
      fixture.executor.executeAsync(pulses(2)).isActive shouldBe true
      fixture.starts.size shouldBe 0
      fixture.engine.played shouldBe listOf(2)
      fixture.executor.release()
      fixture.engine.stops shouldBe 1
      fixture.engine.disposals shouldBe 1
    }

    test("only the latest request during one engine start plays") {
      val fixture = StartFixture()
      val handles = (1..3).map { fixture.executor.executeAsync(pulses(it)) }
      handles.map { it.isActive } shouldBe listOf(false, false, true)
      fixture.starts.size shouldBe 1
      fixture.runStarts()
      fixture.engine.played shouldBe listOf(3)
      handles.last().isActive shouldBe true
      fixture.executor.release()
    }

    test("a silent request during the engine start replaces the pending playback") {
      val fixture = StartFixture()
      fixture.executor.executeAsync(pulses(1))
      val silent = fixture.executor.executeAsync(HapticPattern(listOf(pulse(0, 0f))))
      fixture.runStarts()
      fixture.engine.played shouldBe emptyList()
      silent.isActive shouldBe true
      fixture.executor.release()
    }

    test("the engine start time does not shorten the playback") {
      val clock = TestTimeSource()
      val fixture = StartFixture(clock)
      val handle = fixture.executor.executeAsync(pulses(1))
      clock += 5_000.milliseconds
      handle.isActive shouldBe true
      fixture.runStarts()
      clock += 99.milliseconds
      handle.isActive shouldBe true
      fixture.executor.release()
    }

    test("changing the event list while the engine starts does not change the playback") {
      val clock = TestTimeSource()
      val fixture = StartFixture(clock)
      val events = mutableListOf(pulse(0L, 1f))
      val handle = fixture.executor.executeAsync(HapticPattern(events))
      events.clear()
      fixture.runStarts()
      clock += 99.milliseconds
      handle.isActive shouldBe true
      clock += 1.milliseconds
      handle.isActive shouldBe false
      fixture.executor.release()
    }

    test("execute returns when the playback ends, not when the engine is still starting") {
      runTest {
        val fixture = StartFixture(testTimeSource)
        HapticManager.initializeExecutor(fixture.executor)
        val direct = StartFixture(testTimeSource)
        val managed = launch { HapticManager.execute(pulses(1)) }
        val executed = launch { direct.executor.execute(pulses(1)) }
        delay(500)
        managed.isCompleted shouldBe false
        executed.isCompleted shouldBe false
        fixture.runStarts()
        direct.runStarts()
        delay(50)
        managed.isCompleted shouldBe false
        executed.isCompleted shouldBe false
        joinAll(managed, executed)
        fixture.engine.played shouldBe listOf(1)
        direct.engine.played shouldBe listOf(1)
        HapticManager.release()
      }
    }

    test("a failed creation, a failed start, or a stop during the start ends the playback and allows a retry") {
      val failures = listOf<(StartDriver) -> Unit>(
        { it.failCreation = true },
        { it.failStart = true },
        { it.duringStart = { engine -> engine.onStopped() } },
      )
      for (fail in failures) {
        val fixture = StartFixture()
        fail(fixture.driver)
        val handle = fixture.executor.executeAsync(pulses(1))
        fixture.runStarts()
        handle.isActive shouldBe false
        fixture.driver.engines.all { it.played.isEmpty() && it.disposals == 1 } shouldBe true
        fixture.driver.failCreation = false
        fixture.driver.failStart = false
        fixture.driver.duringStart = { }
        val retry = fixture.executor.executeAsync(pulses(2))
        fixture.runStarts()
        retry.isActive shouldBe true
        fixture.driver.engines.last().played shouldBe listOf(2)
        fixture.executor.release()
      }
    }

    test("a start failure lets suspending callers return") {
      runTest {
        val fixture = StartFixture()
        fixture.driver.failStart = true
        val job = launch(start = CoroutineStart.UNDISPATCHED) { fixture.executor.execute(pulses(1)) }
        fixture.runStarts()
        job.join()
        fixture.engine.played shouldBe emptyList()
      }
    }

    test("an engine whose playback was cancelled while it started stops when idle") {
      val starts = mutableListOf<() -> Unit>()
      val timers = mutableListOf<() -> Unit>()
      val driver = StartDriver()
      val executor = DefaultIosHapticExecutor(
        TestTimeSource(),
        driver,
        enqueueEngineStart = { starts += it },
        scheduleIdleStop = { _, stop -> timers += stop },
      )
      executor.executeAsync(pulses(1)).cancel()
      starts.single()()
      timers.single()()
      driver.engines.single().disposals shouldBe 1
      executor.executeAsync(pulses(2))
      starts.last()()
      driver.engines.last().played shouldBe listOf(2)
      executor.release()
    }

    test("a late stop of the old engine cannot cancel a playback whose engine is starting") {
      val fixture = StartFixture()
      fixture.executor.executeAsync(pulses(1))
      fixture.runStarts()
      val oldStopped = fixture.engine.onStopped
      oldStopped()
      val next = fixture.executor.executeAsync(pulses(2))
      oldStopped()
      next.isActive shouldBe true
      fixture.runStarts()
      oldStopped()
      next.isActive shouldBe true
      fixture.driver.engines.map { it.played } shouldBe listOf(listOf(1), listOf(2))
      fixture.driver.engines.map { it.disposals } shouldBe listOf(1, 0)
      fixture.executor.release()
    }
  })

private fun pulses(count: Int): HapticPattern = HapticPattern(List(count) { pulse(it * 100L, 1f) })

private fun pulse(start: Long, intensity: Float): ScheduledHapticEvent = ScheduledHapticEvent(
  startTimeMs = start,
  durationMs = 100L,
  intensity = HapticIntensity.Custom(intensity),
)

private class StartFixture(clock: TimeSource = TestTimeSource()) {
  val driver = StartDriver()
  val engine: StartEngine get() = driver.engines.first()
  val starts = mutableListOf<() -> Unit>()
  val executor = DefaultIosHapticExecutor(clock, driver, enqueueEngineStart = { starts += it })

  fun runStarts() {
    while (starts.isNotEmpty()) starts.removeAt(0).invoke()
  }
}

private class StartDriver : IosHapticDriver {
  override val supportsHaptics: Boolean = true
  val engines = mutableListOf<StartEngine>()
  var failCreation = false
  var failStart = false
  var duringStart: (StartEngine) -> Unit = { }
  var duringDispose: () -> Unit = { }

  override fun createEngine(): IosHapticEngine? = if (failCreation) null else StartEngine(this).also { engines += it }
}

private class StartEngine(private val driver: StartDriver) : IosHapticEngine {
  override var onStopped: () -> Unit = { }
  val played = mutableListOf<Int>()
  var stops = 0
  var disposals = 0

  override fun start(): Boolean {
    driver.duringStart(this)
    return !driver.failStart
  }

  override fun play(pattern: CHHapticPattern): () -> Unit {
    val entries = pattern.exportDictionaryAndReturnError(null)!![CHHapticPatternKeyPattern] as List<*>
    played += entries.size
    return { stops++ }
  }

  override fun dispose() {
    disposals++
    driver.duringDispose()
  }
}

private class Signal {
  private val semaphore = dispatch_semaphore_create(0)

  fun send() {
    dispatch_semaphore_signal(semaphore)
  }

  /** Returns false after five seconds so that a deadlock fails the test instead of hanging it. */
  fun await(): Boolean = dispatch_semaphore_wait(semaphore, dispatch_time(DISPATCH_TIME_NOW, 5L * NSEC_PER_SEC.toLong())) == 0L
}

private class Flag {
  @Volatile
  private var value = false

  operator fun getValue(owner: Any?, property: Any?): Boolean = value

  operator fun setValue(owner: Any?, property: Any?, newValue: Boolean) {
    value = newValue
  }
}
