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
@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package io.github.compose.jindong.core.executor

import io.github.compose.jindong.core.model.HapticControlPoint
import io.github.compose.jindong.core.model.HapticCurve
import io.github.compose.jindong.core.model.HapticEventType
import io.github.compose.jindong.core.model.HapticIntensity
import io.github.compose.jindong.core.model.HapticPattern
import io.github.compose.jindong.core.model.ScheduledHapticEvent
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import platform.CoreHaptics.CHHapticEventParameterIDHapticIntensity
import platform.CoreHaptics.CHHapticEventParameterIDHapticSharpness
import platform.CoreHaptics.CHHapticEventTypeHapticContinuous
import platform.CoreHaptics.CHHapticEventTypeHapticTransient
import platform.CoreHaptics.CHHapticPatternKeyEvent
import platform.CoreHaptics.CHHapticPatternKeyEventParameters
import platform.CoreHaptics.CHHapticPatternKeyEventType
import platform.CoreHaptics.CHHapticPatternKeyParameterCurve
import platform.CoreHaptics.CHHapticPatternKeyParameterCurveControlPoints
import platform.CoreHaptics.CHHapticPatternKeyParameterID
import platform.CoreHaptics.CHHapticPatternKeyParameterValue
import platform.CoreHaptics.CHHapticPatternKeyPattern
import platform.CoreHaptics.CHHapticPatternKeyTime
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TestTimeSource
import kotlin.time.TimeSource

class IosPlaybackTest :
  FunSpec({
    test("all independent players share one absolute engine start and one cancellation handle") {
      val fixture = IosFixture()
      val pattern = mixedPattern()
      val handle = fixture.executor.executeAsync(pattern)
      fixture.engine.players.size shouldBe 3
      fixture.engine.players.map { it.startTimes.single() } shouldBe listOf(12.01, 12.01, 12.01)
      handle.cancel()
      fixture.engine.players.map { it.stops } shouldBe listOf(1, 1, 1)
      fixture.executor.release()
      fixture.engine.disposals shouldBe 1
    }

    test("completion needs every player and never truncates the last transient") {
      val clock = TestTimeSource()
      val fixture = IosFixture(clock)
      val handle = fixture.executor.executeAsync(mixedPattern())
      clock += 510.milliseconds
      handle.isActive shouldBe true
      fixture.engine.players[0].onCompletion(null)
      fixture.engine.players[1].onCompletion(null)
      fixture.drainCallbacks()
      handle.isActive shouldBe true
      fixture.engine.players[2].onCompletion(null)
      fixture.drainCallbacks()
      handle.isActive shouldBe false
      fixture.engine.players.map { it.stops } shouldBe listOf(0, 0, 0)
      fixture.executor.release()
      fixture.engine.players.map { it.stops } shouldBe listOf(0, 0, 0)
    }

    test("native completion preserves trailing logical silence and the scheduling lead") {
      val clock = TestTimeSource()
      val fixture = IosFixture(clock)
      val handle = fixture.executor.executeAsync(HapticPattern(listOf(iosEvent(0, 0, HapticEventType.TRANSIENT)), 100))
      fixture.engine.players.single().onCompletion(null)
      fixture.drainCallbacks()
      clock += 100.milliseconds
      handle.isActive shouldBe true
      clock += 10.milliseconds
      handle.isActive shouldBe false
      fixture.executor.release()
    }

    test("partial player start or creation failure stops every created player and allows retry") {
      for (failCreation in listOf(false, true)) {
        val fixture = IosFixture()
        fixture.engine.failCreationAt = if (failCreation) 1 else null
        fixture.engine.failStartAt = if (failCreation) null else 1
        val failed = fixture.executor.executeAsync(mixedPattern())
        failed.isActive shouldBe false
        (failed.failure is IllegalStateException) shouldBe true
        fixture.engine.players.all { it.stops == 1 } shouldBe true
        fixture.engine.failCreationAt = null
        fixture.engine.failStartAt = null
        val next = fixture.executor.executeAsync(HapticPattern(listOf(iosEvent(0, 100))))
        next.isActive shouldBe true
        fixture.executor.release()
      }
    }

    test("reset invalidates immediately and its queued callback cannot cancel a replacement engine") {
      for (reset in listOf(true, false)) {
        val fixture = IosFixture()
        val old = fixture.executor.executeAsync(mixedPattern())
        val oldCompletion = fixture.engine.players.first().onCompletion
        val invalidation = if (reset) fixture.engine.onReset else fixture.engine.onStopped
        invalidation()
        val next = fixture.executor.executeAsync(HapticPattern(listOf(iosEvent(0, 100))))
        fixture.driver.engines.size shouldBe 2
        oldCompletion(null)
        invalidation()
        fixture.drainCallbacks()
        old.isActive shouldBe false
        next.isActive shouldBe true
        fixture.driver.engines[0].disposals shouldBe 1
        fixture.driver.engines[1].players.single().stops shouldBe 0
        fixture.executor.release()
      }
    }

    test("reset cancels current feedback without replay and prepares the next trigger") {
      val fixture = IosFixture()
      val handle = fixture.executor.executeAsync(mixedPattern())
      fixture.engine.onReset()
      fixture.drainCallbacks()
      handle.isActive shouldBe false
      fixture.engine.players.map { it.stops } shouldBe listOf(1, 1, 1)
      fixture.driver.engines.size shouldBe 1
      fixture.executor.executeAsync(HapticPattern(listOf(iosEvent(0, 100))))
      fixture.driver.engines.size shouldBe 2
      fixture.executor.release()
    }

    test("reset and stopped callbacks retain cleanup failures and wake suspended playback") {
      for (reset in listOf(true, false)) {
        runTest {
          val fixture = IosFixture()
          val handle = fixture.executor.executeAsync(mixedPattern())
          val result = async(Dispatchers.Unconfined) { runCatching { handle.awaitCompletion() } }
          val invalidation = if (reset) fixture.engine.onReset else fixture.engine.onStopped
          fixture.engine.failStopAt = 1
          invalidation()
          fixture.drainCallbacks()
          val failure = handle.failure!!
          failure.message shouldBe "player cancellation failed"
          result.await().exceptionOrNull() shouldBe failure
          handle.isActive shouldBe false
          fixture.engine.players.map { it.stops } shouldBe listOf(1, 1, 1)
          fixture.engine.disposals shouldBe 1
          val next = fixture.executor.executeAsync(HapticPattern(listOf(iosEvent(0, 100))))
          invalidation()
          fixture.drainCallbacks()
          next.isActive shouldBe true
          next.failure shouldBe null
          handle.failure shouldBe failure
          fixture.executor.release()
        }
      }
    }

    test("an old engine disposal failure cannot fail its silent replacement") {
      for (reset in listOf(true, false)) {
        val fixture = IosFixture()
        fixture.executor.executeAsync(mixedPattern())
        (if (reset) fixture.engine.onReset else fixture.engine.onStopped)()
        val silent = fixture.executor.executeAsync(HapticPattern(emptyList(), 100))
        fixture.engine.failDisposal = true
        fixture.drainCallbacks()
        silent.isActive shouldBe true
        silent.failure shouldBe null
        fixture.engine.disposals shouldBe 1
        fixture.executor.release()
      }
    }

    test("an old engine reset cannot cancel its silent replacement") {
      for (reset in listOf(true, false)) {
        val clock = TestTimeSource()
        val fixture = IosFixture(clock)
        val old = fixture.executor.executeAsync(mixedPattern())
        val invalidation = if (reset) fixture.engine.onReset else fixture.engine.onStopped
        invalidation()
        val silent = fixture.executor.executeAsync(HapticPattern(emptyList(), 100))
        fixture.drainCallbacks()
        old.isActive shouldBe false
        silent.isActive shouldBe true
        fixture.driver.engines.size shouldBe 1
        fixture.engine.disposals shouldBe 1
        clock += 100.milliseconds
        silent.isActive shouldBe false
        fixture.executor.executeAsync(HapticPattern(listOf(iosEvent(0, 100)))).isActive shouldBe true
        fixture.driver.engines.size shouldBe 2
        fixture.executor.release()
      }
    }

    test("synchronous native callbacks are queued outside native start and stop") {
      val clock = TestTimeSource()
      val fixture = IosFixture(clock)
      fixture.engine.completeDuringStart = true
      fixture.engine.completeDuringStop = true
      val handle = fixture.executor.executeAsync(mixedPattern())
      fixture.callbacks.size shouldBe 3
      handle.isActive shouldBe true
      clock += 510.milliseconds
      fixture.drainCallbacks()
      handle.isActive shouldBe false
      fixture.engine.players.all { it.stops == 0 } shouldBe true
      fixture.executor.release()
    }

    test("native completion failure cancels all players and does not affect a later session") {
      val fixture = IosFixture()
      val old = fixture.executor.executeAsync(mixedPattern())
      val failureCallback = fixture.engine.players.first().onCompletion
      failureCallback(IllegalStateException("native callback failed"))
      fixture.drainCallbacks()
      old.isActive shouldBe false
      old.failure?.message shouldBe "native callback failed"
      fixture.engine.players.all { it.stops == 1 } shouldBe true
      val next = fixture.executor.executeAsync(HapticPattern(listOf(iosEvent(0, 100))))
      failureCallback(null)
      fixture.drainCallbacks()
      next.isActive shouldBe true
      fixture.executor.release()
    }

    test("a player cancellation failure still stops every player and is reported") {
      val fixture = IosFixture()
      fixture.engine.failStopAt = 1
      val handle = fixture.executor.executeAsync(mixedPattern())
      shouldThrow<IllegalStateException> { handle.cancel() }.message shouldBe "player cancellation failed"
      fixture.engine.players.map { it.stops } shouldBe listOf(1, 1, 1)
      handle.isActive shouldBe false
      fixture.engine.failStopAt = null
      fixture.executor.executeAsync(HapticPattern(listOf(iosEvent(0, 100)))).isActive shouldBe true
      fixture.executor.release()
    }

    test("a player cancellation failure is suppressed onto a native completion failure") {
      val fixture = IosFixture()
      fixture.engine.failStopAt = 1
      val handle = fixture.executor.executeAsync(mixedPattern())
      val failure = IllegalStateException("native callback failed")
      fixture.engine.players.first().onCompletion(failure)
      fixture.drainCallbacks()
      handle.failure shouldBe failure
      failure.suppressedExceptions.single().message shouldBe "player cancellation failed"
      fixture.engine.players.map { it.stops } shouldBe listOf(1, 1, 1)
      fixture.executor.release()
    }

    test("release detaches native callbacks and queued old completion cannot restart playback") {
      val fixture = IosFixture()
      val handle = fixture.executor.executeAsync(mixedPattern())
      fixture.engine.players.first().onCompletion(null)
      fixture.engine.onReset()
      fixture.executor.release()
      fixture.drainCallbacks()
      handle.isActive shouldBe false
      fixture.driver.engines.size shouldBe 1
      fixture.engine.disposals shouldBe 1
      shouldThrow<IllegalStateException> { fixture.executor.executeAsync(mixedPattern()) }
    }

    test("native adapter exports transient types and normalized absolute parameter curves") {
      val plan = mixedPattern().iosPlaybackPlan(HapticDeviceCapabilities(true, true))
      val curved = plan.players.first().toCHHapticPattern().exportDictionaryAndReturnError(null)!!
      val entries = curved[CHHapticPatternKeyPattern] as List<*>
      val nativeEvent = entries.mapNotNull { (it as Map<*, *>)[CHHapticPatternKeyEvent] as? Map<*, *> }.single()
      nativeEvent[CHHapticPatternKeyEventType] shouldBe CHHapticEventTypeHapticContinuous
      val parameters = (nativeEvent[CHHapticPatternKeyEventParameters] as List<*>).associate { entry ->
        val parameter = entry as Map<*, *>
        parameter[CHHapticPatternKeyParameterID] to (parameter[CHHapticPatternKeyParameterValue] as Number).toFloat()
      }
      parameters[CHHapticEventParameterIDHapticIntensity] shouldBe 1f
      parameters[CHHapticEventParameterIDHapticSharpness] shouldBe 0f
      val curves = entries.mapNotNull { (it as Map<*, *>)[CHHapticPatternKeyParameterCurve] as? Map<*, *> }
      curves.size shouldBe 2
      (curves.first()[CHHapticPatternKeyTime] as Number).toDouble() shouldBe 0.025
      val points = curves.first()[CHHapticPatternKeyParameterCurveControlPoints] as List<*>
      points.map { ((it as Map<*, *>)[CHHapticPatternKeyParameterValue] as Number).toFloat() } shouldBe listOf(0f, 1f)
      points.map { ((it as Map<*, *>)[CHHapticPatternKeyTime] as Number).toDouble() } shouldBe listOf(0.0, 0.1)
      val constant = plan.players[1].toCHHapticPattern().exportDictionaryAndReturnError(null)!!
      val transient = (((constant[CHHapticPatternKeyPattern] as List<*>).single() as Map<*, *>)[CHHapticPatternKeyEvent] as Map<*, *>)
      transient[CHHapticPatternKeyEventType] shouldBe CHHapticEventTypeHapticTransient
    }

    test("an endless pattern schedules the intro and the loop on one engine clock") {
      val fixture = IosFixture()
      val handle = fixture.executor.executeAsync(endlessPattern())
      fixture.engine.players.map { it.plan.loopMs } shouldBe listOf(null, 1000L, 1000L)
      val starts = fixture.engine.players.map { it.startTimes.single() }
      starts[0] shouldBe 12.01
      starts[1] shouldBe 12.01 + 0.2
      starts[2] shouldBe starts[1]
      handle.cancel()
      fixture.engine.players.map { it.stops } shouldBe listOf(1, 1, 1)
      fixture.executor.release()
    }

    test("an intro that completes first leaves the loop active and stoppable") {
      val clock = TestTimeSource()
      val fixture = IosFixture(clock)
      val handle = fixture.executor.executeAsync(endlessPattern())
      fixture.engine.players[0].onCompletion(null)
      fixture.drainCallbacks()
      clock += 1.days
      handle.isActive shouldBe true
      handle.failure shouldBe null
      handle.cancel()
      handle.isActive shouldBe false
      fixture.engine.players.map { it.stops } shouldBe listOf(1, 1, 1)
      fixture.executor.release()
    }

    test("an endless playback is still stopped after every player reports completion") {
      val fixture = IosFixture()
      val handle = fixture.executor.executeAsync(endlessPattern())
      fixture.engine.players.forEach { it.onCompletion(null) }
      fixture.drainCallbacks()
      handle.isActive shouldBe true
      handle.cancel()
      fixture.engine.players.map { it.stops } shouldBe listOf(1, 1, 1)
      fixture.executor.release()
    }

    test("every stop path stops all endless players") {
      val stopActions = listOf<(IosFixture, HapticHandle) -> Unit>(
        { _, handle -> handle.cancel() },
        { fixture, _ -> fixture.executor.executeAsync(HapticPattern(listOf(iosEvent(0, 100)))) },
        { fixture, _ -> fixture.executor.executeAsync(HapticPattern.Empty) },
        { fixture, _ -> fixture.executor.release() },
        { fixture, _ ->
          fixture.engine.onReset()
          fixture.drainCallbacks()
        },
        { fixture, _ ->
          fixture.engine.onStopped()
          fixture.drainCallbacks()
        },
        { fixture, _ ->
          fixture.engine.players[1].onCompletion(IllegalStateException("native callback failed"))
          fixture.drainCallbacks()
        },
      )
      for (stop in stopActions) {
        val fixture = IosFixture()
        val handle = fixture.executor.executeAsync(endlessPattern())
        stop(fixture, handle)
        handle.isActive shouldBe false
        fixture.engine.players.take(3).map { it.stops } shouldBe listOf(1, 1, 1)
        fixture.executor.release()
      }
    }

    test("cancelling execute stops an endless pattern") {
      runTest {
        val fixture = IosFixture()
        val job = launch(Dispatchers.Unconfined) { fixture.executor.execute(endlessPattern()) }
        job.isActive shouldBe true
        job.cancel()
        job.join()
        fixture.engine.players.map { it.stops } shouldBe listOf(1, 1, 1)
        fixture.executor.release()
      }
    }

    test("a failed start of any endless player stops the ones already started") {
      for (index in 0..2) {
        val fixture = IosFixture()
        fixture.engine.failStartAt = index
        val handle = fixture.executor.executeAsync(endlessPattern())
        handle.isActive shouldBe false
        handle.failure?.message shouldBe "player start failed"
        fixture.engine.players.map { it.stops } shouldBe listOf(1, 1, 1)
        fixture.executor.release()
      }
    }

    test("an endless player that refuses to stop shuts the engine down") {
      for (failStart in listOf(true, false)) {
        val fixture = IosFixture()
        fixture.engine.failStopAt = 1
        if (failStart) fixture.engine.failStartAt = 2
        val handle = fixture.executor.executeAsync(endlessPattern())
        if (!failStart) shouldThrow<IllegalStateException> { handle.cancel() }.message shouldBe "player cancellation failed"
        handle.isActive shouldBe false
        fixture.engine.disposals shouldBe 1
        fixture.executor.executeAsync(HapticPattern(listOf(iosEvent(0, 100)))).isActive shouldBe true
        fixture.driver.engines.size shouldBe 2
        fixture.executor.release()
      }
    }

    test("a silent endless pattern stays active without native players") {
      val clock = TestTimeSource()
      val fixture = IosFixture(clock)
      val handle = fixture.executor.executeAsync(HapticPattern(emptyList(), 100, loopStartMs = 0))
      clock += 1.days
      handle.isActive shouldBe true
      handle.cancel()
      handle.isActive shouldBe false
      fixture.executor.release()
    }
  })

/** A 200 ms intro, then a 1000 ms lap with one constant and one curved event and trailing silence. */
private fun endlessPattern(): HapticPattern {
  val rise = HapticCurve(listOf(HapticControlPoint(0, 0f), HapticControlPoint(100, 1f)))
  return HapticPattern(
    listOf(iosEvent(0, 100), iosEvent(200, 100), iosEvent(400, 100, intensityCurve = rise)),
    durationMs = 1200,
    loopStartMs = 200,
  )
}

private fun mixedPattern(): HapticPattern {
  val rise = HapticCurve(listOf(HapticControlPoint(0, 0f), HapticControlPoint(100, 1f)))
  return HapticPattern(
    listOf(
      iosEvent(25, 100, intensityCurve = rise, sharpnessCurve = rise),
      iosEvent(500, 0, HapticEventType.TRANSIENT),
      iosEvent(25, 100, intensityCurve = rise),
    ),
  )
}

private fun iosEvent(
  start: Long,
  duration: Long,
  type: HapticEventType = HapticEventType.CONTINUOUS,
  intensityCurve: HapticCurve? = null,
  sharpnessCurve: HapticCurve? = null,
): ScheduledHapticEvent = ScheduledHapticEvent(
  startTimeMs = start,
  durationMs = duration,
  intensity = HapticIntensity.STRONG,
  eventType = type,
  intensityCurve = intensityCurve,
  sharpnessCurve = sharpnessCurve,
)

internal class IosFixture(clock: TimeSource = TestTimeSource(), dispatcher: CoroutineDispatcher = Dispatchers.Default) {
  val callbacks = mutableListOf<() -> Unit>()
  val driver = FakeIosDriver()
  val engine: FakeIosEngine get() = driver.engines.first()
  val engineStarts = mutableListOf<() -> Unit>()
  var delaysEngineStart = false
  val executor = DefaultIosHapticExecutor(
    clock,
    driver,
    dispatcher,
    enqueueCallback = { callbacks += it },
    enqueueEngineStart = { if (delaysEngineStart) engineStarts += it else it() },
  )
  init {
    driver.engines += FakeIosEngine()
  }
  fun drainCallbacks() {
    while (callbacks.isNotEmpty()) callbacks.removeAt(0).invoke()
  }
}

internal class FakeIosDriver : IosHapticDriver {
  override val supportsHaptics: Boolean = true
  val engines = mutableListOf<FakeIosEngine>()
  private var created = 0
  override fun createEngine(): IosHapticEngine {
    if (created == engines.size) engines += FakeIosEngine()
    return engines[created++]
  }
}

internal class FakeIosEngine : IosHapticEngine {
  override val currentTimeSeconds: Double = 12.0
  override var onStopped: () -> Unit = { }
  override var onReset: () -> Unit = { }
  val players = mutableListOf<FakeIosPlayer>()
  var failCreationAt: Int? = null
  var failStartAt: Int? = null
  var failStopAt: Int? = null
  var completeDuringStart = false
  var completeDuringStop = false
  var failDisposal = false
  var failControls = false
  var disposals = 0
  override fun start() { }
  override fun createPlayer(plan: IosPlayerPlan): IosHapticPlayer {
    check(failCreationAt != players.size) { "player creation failed" }
    return FakeIosPlayer(players.size, this, plan).also { players += it }
  }
  override fun dispose() {
    disposals++
    check(!failDisposal) { "engine disposal failed" }
  }
}

internal class FakeIosPlayer(private val index: Int, private val engine: FakeIosEngine, val plan: IosPlayerPlan) : IosHapticPlayer {
  override var onCompletion: (Throwable?) -> Unit = { }
  val startTimes = mutableListOf<Double>()
  val controls = mutableListOf<IosHapticControls>()
  var stops = 0
  override fun start(timeSeconds: Double) {
    check(engine.failStartAt != index) { "player start failed" }
    startTimes += timeSeconds
    if (engine.completeDuringStart) onCompletion(null)
  }
  override fun sendControls(controls: IosHapticControls) {
    check(!engine.failControls) { "player update failed" }
    this.controls += controls
  }
  override fun stop() {
    stops++
    check(engine.failStopAt != index) { "player cancellation failed" }
    if (engine.completeDuringStop) onCompletion(null)
  }
}
