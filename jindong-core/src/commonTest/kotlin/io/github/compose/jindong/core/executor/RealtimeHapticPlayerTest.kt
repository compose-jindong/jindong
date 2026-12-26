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

import io.github.compose.jindong.core.ExperimentalJindongApi
import io.github.compose.jindong.core.fake.FakeHapticExecutor
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.testTimeSource
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalCoroutinesApi::class, ExperimentalJindongApi::class)
class RealtimeHapticPlayerTest :
  FunSpec({
    test("a burst is conflated and its last value is delivered after the update interval") {
      runTest {
        val fixture = RealtimeFixture(this)
        fixture.player.start(0.1f)
        for (step in 2..9) fixture.player.update(step / 10f, 0.5f)
        advance(49)
        fixture.output.applied shouldBe emptyList()
        advance(1)
        fixture.output.applied shouldBe listOf(0.9f to 0.5f)
        fixture.player.update(0.2f, 0.4f)
        advance(49)
        fixture.output.applied.size shouldBe 1
        advance(1)
        fixture.output.applied.last() shouldBe (0.2f to 0.4f)
      }
    }

    test("the vibration ends by itself at the idle limit and later updates do nothing") {
      runTest {
        val fixture = RealtimeFixture(this)
        fixture.player.start(0.5f)
        advance(9_999)
        fixture.player.isActive shouldBe true
        fixture.output.stops shouldBe 0
        advance(1)
        fixture.player.isActive shouldBe false
        fixture.output.stops shouldBe 1
        fixture.player.update(1f, 1f)
        advance(1_000)
        fixture.player.isActive shouldBe false
        fixture.output.applied shouldBe emptyList()
      }
    }

    test("repeating the same values postpones the idle limit") {
      runTest {
        val fixture = RealtimeFixture(this)
        fixture.player.start(0.5f)
        advance(9_000)
        fixture.player.update(0.5f, 0.5f)
        advance(9_999)
        fixture.player.isActive shouldBe true
        advance(1)
        fixture.player.isActive shouldBe false
      }
    }

    test("stop ends playback immediately and drops a pending update") {
      runTest {
        val fixture = RealtimeFixture(this)
        fixture.player.start(0.5f)
        fixture.player.update(0.9f, 0.5f)
        fixture.player.stop()
        fixture.player.isActive shouldBe false
        fixture.output.stops shouldBe 1
        fixture.player.update(1f, 1f)
        fixture.player.stop()
        advance(20_000)
        fixture.output.applied shouldBe emptyList()
        fixture.output.stops shouldBe 1
      }
    }

    test("a newer playback stops the player and a stale stop or update cannot affect it") {
      runTest {
        val fixture = RealtimeFixture(this)
        fixture.player.start(0.5f)
        fixture.player.update(0.9f, 0.5f)
        var patternStops = 0
        val pattern = fixture.sessions.start { NativePlayback(60_000) { patternStops++ } }
        fixture.player.isActive shouldBe false
        fixture.output.stops shouldBe 1
        fixture.player.stop()
        fixture.player.update(1f, 1f)
        advance(20_000)
        pattern.isActive shouldBe true
        patternStops shouldBe 0
        fixture.output.applied shouldBe emptyList()
      }
    }

    test("starting the player stops a pattern whose stale handle cannot stop the player") {
      runTest {
        val fixture = RealtimeFixture(this)
        var patternStops = 0
        val pattern = fixture.sessions.start { NativePlayback(60_000) { patternStops++ } }
        fixture.player.start(0.5f)
        pattern.isActive shouldBe false
        patternStops shouldBe 1
        pattern.cancel()
        fixture.player.isActive shouldBe true
        fixture.output.stops shouldBe 0
      }
    }

    test("the first loop does not touch a restarted playback") {
      runTest {
        val fixture = RealtimeFixture(this)
        fixture.player.start(0.5f)
        advance(5_000)
        fixture.player.start(0.6f)
        fixture.outputs.map { it.stops } shouldBe listOf(1, 0)
        advance(9_999)
        fixture.player.isActive shouldBe true
        advance(1)
        fixture.outputs.map { it.stops } shouldBe listOf(1, 1)
      }
    }

    test("values are clamped and calls with NaN are ignored without postponing the idle limit") {
      runTest {
        val fixture = RealtimeFixture(this)
        fixture.player.start(Float.NaN)
        fixture.player.start(1f, Float.NaN)
        fixture.outputs.size shouldBe 0
        fixture.player.start(-1f, 2f)
        fixture.output.initial shouldBe (0f to 1f)
        fixture.player.isActive shouldBe true
        advance(5_000)
        fixture.player.update(Float.POSITIVE_INFINITY, -3f)
        advance(50)
        fixture.output.applied shouldBe listOf(1f to 0f)
        advance(4_000)
        fixture.player.update(Float.NaN, 0.5f)
        fixture.player.update(0.5f, Float.NaN)
        advance(5_949)
        fixture.player.isActive shouldBe true
        advance(1)
        fixture.player.isActive shouldBe false
        fixture.output.applied.size shouldBe 1
      }
    }

    test("native failures and a released executor leave the player inactive without throwing") {
      runTest {
        val fixture = RealtimeFixture(this)
        fixture.failOpen = true
        fixture.player.start(0.5f)
        fixture.player.isActive shouldBe false
        fixture.player.failure?.message shouldBe "native start failed"
        fixture.failOpen = false
        fixture.player.start(0.5f)
        fixture.player.failure shouldBe null
        fixture.output.failUpdate = true
        fixture.player.update(0.9f, 0.5f)
        advance(50)
        fixture.player.isActive shouldBe false
        fixture.output.stops shouldBe 1
        fixture.player.stop()
        fixture.player.failure?.message shouldBe "native update failed"
        fixture.player.start(0.5f)
        fixture.sessions.release { }
        fixture.player.isActive shouldBe false
        fixture.output.stops shouldBe 1
        fixture.player.start(0.5f)
        fixture.player.isActive shouldBe false
        fixture.player.failure?.message shouldBe "HapticExecutor has been released"
        fixture.outputs.size shouldBe 2
      }
    }

    test("the output is refreshed without an update when it asks for it") {
      runTest {
        val fixture = RealtimeFixture(this)
        fixture.player.start(0.5f)
        fixture.output.refreshAfter = 3_000.milliseconds
        advance(50)
        fixture.output.applied.size shouldBe 0
        advance(3_000)
        fixture.output.applied shouldBe listOf(0.5f to 0.5f)
      }
    }

    test("an executor without realtime support provides a player that stays inactive") {
      val player = FakeHapticExecutor().createPlayer()
      player.start(1f)
      player.update(0.5f, 0.5f)
      player.isActive shouldBe false
      player.stop()
    }
  })

/** Advances past every task scheduled up to and including [millis] from now. */
@OptIn(ExperimentalCoroutinesApi::class)
private fun TestScope.advance(millis: Long) {
  runCurrent()
  advanceTimeBy(millis)
  runCurrent()
}

@OptIn(ExperimentalCoroutinesApi::class)
private class RealtimeFixture(scope: TestScope) {
  val sessions = PlaybackSessions(scope.testTimeSource)
  val outputs = mutableListOf<FakeRealtimeOutput>()
  val output: FakeRealtimeOutput get() = outputs.last()
  var failOpen = false
  val player = RealtimeHapticPlayer(sessions, scope.testTimeSource, StandardTestDispatcher(scope.testScheduler)) { target ->
    check(!failOpen) { "native start failed" }
    FakeRealtimeOutput(target).also { outputs += it }
  }
}

private class FakeRealtimeOutput(target: RealtimeTarget) : RealtimeOutput {
  val initial = target.intensity to target.sharpness
  val applied = mutableListOf<Pair<Float, Float>>()
  var stops = 0
  var failUpdate = false
  var refreshAfter: Duration = Duration.INFINITE
  private var last = initial

  override val playback = NativePlayback(Long.MAX_VALUE) { stops++ }
  override val minUpdateInterval = 50.milliseconds
  override val refreshIn: Duration get() = refreshAfter

  override fun update(target: RealtimeTarget): Boolean {
    check(!failUpdate) { "native update failed" }
    val next = target.intensity to target.sharpness
    if (next == last && refreshAfter == Duration.INFINITE) return false
    refreshAfter = Duration.INFINITE
    last = next
    applied += next
    return true
  }
}
