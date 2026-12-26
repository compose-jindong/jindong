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

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.testTimeSource
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TestTimeSource

@OptIn(ExperimentalCoroutinesApi::class)
class PlaybackSessionsTest :
  FunSpec({
    test("replacement stops the old native playback before starting the new one") {
      val events = mutableListOf<String>()
      val sessions = PlaybackSessions()
      val old = sessions.start { NativePlayback(1000) { events += "stop old" } }
      val next = sessions.start {
        events += "start new"
        NativePlayback(1000) { events += "stop new" }
      }
      old.cancel()
      events shouldBe listOf("stop old", "start new")
      next.isActive shouldBe true
      next.cancel()
      next.cancel()
      events shouldBe listOf("stop old", "start new", "stop new")
    }

    test("silent sessions stay active until logical expiry without native output") {
      val clock = TestTimeSource()
      val sessions = PlaybackSessions(clock)
      val silent = sessions.start { NativePlayback(100) }
      silent.isActive shouldBe true
      clock += 100.milliseconds
      silent.isActive shouldBe false
      sessions.start { NativePlayback(0) }.isActive shouldBe false
    }

    test("suspend completion waits exactly for playback and stops once") {
      runTest {
        var stops = 0
        val session = PlaybackSessions().start { NativePlayback(103) { stops++ } }
        session.awaitCompletion()
        testScheduler.currentTime shouldBe 103L
        stops shouldBe 1
        session.isActive shouldBe false
      }
    }

    test("coroutine cancellation stops native playback and propagates cancellation") {
      runTest {
        var stops = 0
        val session = PlaybackSessions().start { NativePlayback(1000) { stops++ } }
        val job = launch(start = CoroutineStart.UNDISPATCHED) { session.awaitCompletion() }
        job.cancel()
        job.join()
        job.isCancelled shouldBe true
        stops shouldBe 1
        session.isActive shouldBe false
      }
    }

    test("old suspended cleanup cannot stop the replacement") {
      runTest {
        val stops = mutableListOf<Int>()
        val sessions = PlaybackSessions()
        val old = sessions.start { NativePlayback(1000) { stops += 1 } }
        val job = launch(start = CoroutineStart.UNDISPATCHED) { old.awaitCompletion() }
        val next = sessions.start { NativePlayback(1000) { stops += 2 } }
        job.join()
        stops shouldBe listOf(1)
        next.isActive shouldBe true
        next.cancel()
      }
    }

    test("start failure leaves no current playback and permits a later start") {
      val sessions = PlaybackSessions()
      var stops = 0
      val old = sessions.start { NativePlayback(1000) { stops++ } }
      shouldThrow<IllegalStateException> { sessions.start { error("native start failed") } }
      old.isActive shouldBe false
      stops shouldBe 1
      sessions.start { null }.isActive shouldBe false
      sessions.start { NativePlayback(1000) }.isActive shouldBe true
      sessions.release { }
    }

    test("engine invalidation cancels the session without replaying it") {
      val sessions = PlaybackSessions()
      var stops = 0
      val old = sessions.start { NativePlayback(1000) { stops++ } }
      sessions.cancelNative()
      old.isActive shouldBe false
      stops shouldBe 1
      sessions.start { NativePlayback(1000) }.isActive shouldBe true
      sessions.release { }
    }

    test("engine invalidation leaves a silent session waiting") {
      val sessions = PlaybackSessions()
      val silent = sessions.start { NativePlayback(1000) }
      sessions.cancelNative()
      silent.isActive shouldBe true
      silent.cancel()
    }

    test("a waiter that resumes inline cannot start playback inside a replacement") {
      runTest {
        val events = mutableListOf<String>()
        val sessions = PlaybackSessions()
        val first = sessions.start { NativePlayback(1000) { events += "stop first" } }
        var fromWaiter: HapticHandle? = null
        launch(Dispatchers.Unconfined) {
          first.awaitCompletion()
          fromWaiter = sessions.start { NativePlayback(1000) { events += "stop waiter's" } }
        }
        val replacement = sessions.start { NativePlayback(1000) { events += "stop replacement" } }
        events shouldBe listOf("stop first", "stop replacement")
        replacement.isActive shouldBe false
        fromWaiter!!.isActive shouldBe true
        fromWaiter!!.cancel()
      }
    }

    test("a pending session is active until it begins and then lasts its full duration") {
      runTest {
        val sessions = PlaybackSessions(testTimeSource)
        val session = sessions.start { pendingPlayback { NativePlayback(100) } }
        val job = launch(start = CoroutineStart.UNDISPATCHED) { session.awaitCompletion() }
        delay(500)
        session.isActive shouldBe true
        job.isCompleted shouldBe false
        sessions.beginPending()
        job.join()
        testScheduler.currentTime shouldBe 600L
        session.isActive shouldBe false
      }
    }

    test("a pending session that was cancelled or replaced never begins") {
      runTest {
        val begun = mutableListOf<String>()
        fun pending(name: String) = pendingPlayback {
          begun += name
          NativePlayback(100)
        }
        val sessions = PlaybackSessions()
        val cancelled = sessions.start { pending("cancelled") }
        val waiter = launch(start = CoroutineStart.UNDISPATCHED) { cancelled.awaitCompletion() }
        cancelled.cancel()
        waiter.join()
        sessions.beginPending()
        val replaced = sessions.start { pending("replaced") }
        val latest = sessions.start { pending("latest") }
        sessions.beginPending()
        sessions.beginPending()
        begun shouldBe listOf("latest")
        replaced.isActive shouldBe false
        latest.isActive shouldBe true
      }
    }

    test("a pending session that begins without playback ends") {
      val sessions = PlaybackSessions()
      val session = sessions.start { pendingPlayback { null } }
      sessions.beginPending()
      session.isActive shouldBe false
    }

    test("release is idempotent and rejects later playback") {
      val sessions = PlaybackSessions()
      var stops = 0
      var releases = 0
      val active = sessions.start { NativePlayback(1000) { stops++ } }
      sessions.release { releases++ }
      sessions.release { releases++ }
      active.cancel()
      active.isActive shouldBe false
      stops shouldBe 1
      releases shouldBe 1
      shouldThrow<IllegalStateException> { sessions.start { NativePlayback(1000) } }
    }

    test("a stop failure does not replace coroutine cancellation") {
      runTest {
        val session = PlaybackSessions().start { NativePlayback(1000) { error("stop failed") } }
        var observed: Throwable? = null
        val job = launch(start = CoroutineStart.UNDISPATCHED) {
          try {
            session.awaitCompletion()
          } catch (error: Throwable) {
            observed = error
            throw error
          }
        }
        job.cancel()
        job.join()
        (observed is CancellationException) shouldBe true
        observed!!.suppressedExceptions.single().message shouldBe "stop failed"
        session.isActive shouldBe false
      }
    }
  })
