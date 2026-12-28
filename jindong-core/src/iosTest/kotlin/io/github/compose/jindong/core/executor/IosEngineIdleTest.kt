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
@file:OptIn(ExperimentalForeignApi::class)

package io.github.compose.jindong.core.executor

import io.github.compose.jindong.core.model.HapticIntensity
import io.github.compose.jindong.core.model.HapticPattern
import io.github.compose.jindong.core.model.ScheduledHapticEvent
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.cinterop.ExperimentalForeignApi
import platform.darwin.DISPATCH_TIME_NOW
import platform.darwin.NSEC_PER_MSEC
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_global_queue
import platform.darwin.dispatch_semaphore_create
import platform.darwin.dispatch_semaphore_signal
import platform.darwin.dispatch_semaphore_t
import platform.darwin.dispatch_semaphore_wait
import platform.darwin.dispatch_time
import platform.posix.QOS_CLASS_USER_INITIATED
import kotlin.time.TestTimeSource

class IosEngineIdleTest :
  FunSpec({
    test("the engine stops after an idle delay and the next playback starts a new one") {
      val fixture = IdleFixture()
      fixture.executor.executeAsync(pulse())
      fixture.fireTimers()
      fixture.engine.disposals shouldBe 0
      fixture.engine.completePlayers()
      fixture.timers.last().first shouldBe ENGINE_IDLE_STOP_DELAY_MS
      fixture.engine.disposals shouldBe 0
      fixture.fireTimers()
      fixture.engine.disposals shouldBe 1
      fixture.executor.executeAsync(pulse()).isActive shouldBe true
      fixture.engines.map { it.plays } shouldBe listOf(1, 1)
      fixture.executor.release()
      fixture.engines.map { it.disposals } shouldBe listOf(1, 1)
    }

    test("the idle delay is two minutes") {
      ENGINE_IDLE_STOP_DELAY_MS shouldBe 120_000L
    }

    test("patterns in quick succession share the engine and outdated timers do nothing") {
      val fixture = IdleFixture()
      repeat(3) {
        fixture.executor.executeAsync(pulse())
        fixture.engine.completePlayers()
      }
      val latest = fixture.timers.removeAt(fixture.timers.lastIndex)
      fixture.fireTimers()
      fixture.engine.plays shouldBe 3
      fixture.engine.disposals shouldBe 0
      latest.second()
      fixture.engine.disposals shouldBe 1
    }

    test("an idle timer from an earlier playback cannot stop the one that is running") {
      val fixture = IdleFixture()
      fixture.executor.executeAsync(pulse()).cancel()
      val outdated = fixture.timers.toList()
      val running = fixture.executor.executeAsync(pulse())
      outdated.forEach { it.second() }
      running.isActive shouldBe true
      fixture.engines.size shouldBe 1
      fixture.engine.disposals shouldBe 0
      fixture.executor.release()
    }

    test("cancelling a long playback starts the idle delay at once") {
      val fixture = IdleFixture()
      fixture.executor.executeAsync(pulse(durationMs = 20_000L)).cancel()
      fixture.timers.last().first shouldBe ENGINE_IDLE_STOP_DELAY_MS
      fixture.fireTimers()
      fixture.engine.disposals shouldBe 1
    }

    test("an idle stop that fires while a playback starts leaves the engine running") {
      val fixture = IdleFixture()
      fixture.executor.executeAsync(pulse()).cancel()
      val timer = fixture.timers.last().second
      val fired = dispatch_semaphore_create(0)
      var firedDuringStart = true
      fixture.engine.duringPlay = {
        dispatch_async(dispatch_get_global_queue(QOS_CLASS_USER_INITIATED.toLong(), 0u)) {
          timer()
          dispatch_semaphore_signal(fired)
        }
        firedDuringStart = fired.awaitMs(200)
      }
      val next = fixture.executor.executeAsync(pulse())
      fired.awaitMs(5_000) shouldBe true
      firedDuringStart shouldBe false
      next.isActive shouldBe true
      fixture.engines.size shouldBe 1
      fixture.engine.disposals shouldBe 0
      fixture.executor.release()
    }

    test("a playback that fails to start drops its engine, so the next one starts on a new engine") {
      val fixture = IdleFixture()
      fixture.failPlay = true
      fixture.executor.executeAsync(pulse(durationMs = 20_000L)).isActive shouldBe false
      fixture.engine.disposals shouldBe 1
      fixture.failPlay = false
      fixture.executor.executeAsync(pulse()).isActive shouldBe true
      fixture.engines.map { it.plays } shouldBe listOf(0, 1)
      fixture.engines.last().completePlayers()
      fixture.fireTimers()
      fixture.engines.map { it.disposals } shouldBe listOf(1, 1)
    }

    test("release after an idle stop does not stop the engine twice") {
      val fixture = IdleFixture()
      val handle = fixture.executor.executeAsync(pulse())
      fixture.engine.completePlayers()
      fixture.fireTimers()
      handle.cancel()
      fixture.executor.release()
      fixture.engine.stops shouldBe 0
      fixture.engine.disposals shouldBe 1
    }

    test("a late completion of a replaced playback does not start the idle delay") {
      val fixture = IdleFixture()
      fixture.executor.executeAsync(pulse())
      val lateCompletion = fixture.engine.completions.last()
      val running = fixture.executor.executeAsync(pulse())
      fixture.timers.clear()
      lateCompletion(null)
      fixture.timers.size shouldBe 0
      running.isActive shouldBe true
      fixture.executor.release()
    }

    test("a player failure starts the idle delay") {
      val fixture = IdleFixture()
      fixture.executor.executeAsync(pulse())
      fixture.engine.completions.last()(IllegalStateException("player failed"))
      fixture.fireTimers()
      fixture.engine.disposals shouldBe 1
    }

    test("the default timer runs its action") {
      val fired = dispatch_semaphore_create(0)
      dispatchAfter(1L) { dispatch_semaphore_signal(fired) }
      fired.awaitMs(5_000) shouldBe true
    }
  })

private fun pulse(durationMs: Long = 100L): HapticPattern = HapticPattern(listOf(ScheduledHapticEvent(0L, durationMs, HapticIntensity.STRONG)))

/** Returns false when nothing signals within [timeoutMs]. */
private fun dispatch_semaphore_t.awaitMs(timeoutMs: Long): Boolean = dispatch_semaphore_wait(this, dispatch_time(DISPATCH_TIME_NOW, timeoutMs * NSEC_PER_MSEC.toLong())) == 0L

private class IdleFixture : IosHapticDriver {
  override val supportsHaptics: Boolean = true
  val engines = mutableListOf<IdleEngine>()
  val engine: IdleEngine get() = engines.first()
  val timers = mutableListOf<Pair<Long, () -> Unit>>()
  var failPlay = false
  val executor = DefaultIosHapticExecutor(
    TestTimeSource(),
    driver = this,
    enqueueEngineStart = { it() },
    enqueueCallback = { it() },
    scheduleIdleStop = { delayMs, stop -> timers += delayMs to stop },
  )

  override fun createEngine(): IosHapticEngine = IdleEngine(this).also { engines += it }

  fun fireTimers() {
    while (timers.isNotEmpty()) timers.removeAt(0).second()
  }
}

private class IdleEngine(private val fixture: IdleFixture) : IosHapticEngine {
  override var onStopped: () -> Unit = { }
  var duringPlay: () -> Unit = { }
  var plays = 0
  var stops = 0
  var disposals = 0
  override val currentTimeSeconds: Double = 0.0
  override var onReset: () -> Unit = { }
  val completions = mutableListOf<(Throwable?) -> Unit>()

  override fun start() { }

  override fun createPlayer(plan: IosPlayerPlan): IosHapticPlayer = object : IosHapticPlayer {
    override var onCompletion: (Throwable?) -> Unit = { }

    override fun sendControls(controls: IosHapticControls) = Unit

    override fun start(timeSeconds: Double) {
      check(!fixture.failPlay) { "player start failed" }
      duringPlay()
      plays++
      completions += onCompletion
    }

    override fun stop() {
      stops++
    }
  }

  fun completePlayers() {
    completions.forEach { it(null) }
  }

  override fun dispose() {
    disposals++
  }
}
