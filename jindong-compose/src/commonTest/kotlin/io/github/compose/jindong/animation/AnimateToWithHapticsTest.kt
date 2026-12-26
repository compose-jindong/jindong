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
package io.github.compose.jindong.animation

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationEndReason
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.TargetBasedAnimation
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.ui.MotionDurationScale
import io.github.compose.jindong.core.executor.HapticExecutor
import io.github.compose.jindong.core.executor.HapticHandle
import io.github.compose.jindong.core.model.HapticPattern
import io.github.compose.jindong.executor.RecordingHapticExecutor
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.longs.shouldBeInRange
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class AnimateToWithHapticsTest :
  FunSpec({
    test("plays the computed pattern once from the first frame and lets it finish") {
      runTest {
        val frames = Frames(this)
        val executor = RecordingHapticExecutor()
        val knob = Animatable(0f)
        val result = async(frames.clock) {
          knob.animateToWithHaptics(100f, executor, tween(100, easing = LinearEasing)) {
            onCrossing(50.5f) { transient() }
            onSettle { transient() }
          }
        }
        runCurrent()
        executor.asyncPlaybacks.shouldBeEmpty()

        frames.advance(count = 1)
        executor.asyncPlaybacks.single().pattern.startTimes() shouldContainExactly listOf(51L, 100L)

        frames.advance(count = 10)
        result.await().endReason shouldBe AnimationEndReason.Finished
        knob.value shouldBe 100f
        executor.asyncPlaybacks.single().isActive shouldBe true
      }
    }

    test("the crossing falls within the frame in which the running animation passes the value") {
      runTest {
        val frames = Frames(this)
        val executor = RecordingHapticExecutor()
        val knob = Animatable(0f)
        backgroundScope.launch(frames.clock) {
          knob.animateToWithHaptics(90f, executor, spring(dampingRatio = 0.4f)) { onCrossing(90f) { transient() } }
        }
        runCurrent()
        frames.advance(count = 1)
        var passedAt = 0L
        while (knob.value < 90f) {
          frames.advance(count = 1)
          passedAt += Frames.INTERVAL_MS
        }
        executor.asyncPlaybacks.single().pattern.startTimes().first() shouldBeInRange
          (passedAt - Frames.INTERVAL_MS + 1L)..passedAt
      }
    }

    test("cancelling the coroutine stops the haptics") {
      interruptedBy { _, job -> job.cancel() }
    }

    test("snapTo stops the haptics") {
      interruptedBy { knob, _ -> knob.snapTo(0f) }
    }

    test("stop stops the haptics") {
      interruptedBy { knob, _ -> knob.stop() }
    }

    test("a plain animateTo stops the haptics") {
      interruptedBy { knob, _ -> knob.animateTo(0f, tween(50)) }
    }

    test("a new target stops the old haptics and starts from the current value and velocity") {
      runTest {
        val frames = Frames(this)
        val executor = RecordingHapticExecutor()
        val knob = Animatable(0f)
        val spec = spring<Float>(dampingRatio = 0.4f)
        val haptics: AnimationHapticsScope.() -> Unit = {
          onCrossing(20f) { transient() }
          onSettle { transient() }
        }
        val first = launch(frames.clock) { knob.animateToWithHaptics(90f, executor, spec, haptics = haptics) }
        runCurrent()
        frames.advance(count = 5)
        val value = knob.value
        val velocity = knob.velocity
        velocity shouldNotBe 0f

        launch(frames.clock) { knob.animateToWithHaptics(0f, executor, spec, haptics = haptics) }
        runCurrent()
        frames.advance(count = 1)

        first.isCancelled shouldBe true
        executor.asyncPlaybacks.map { it.isActive } shouldContainExactly listOf(false, true)
        executor.asyncPlaybacks.last().pattern shouldBe
          TargetBasedAnimation(spec, Float.VectorConverter, value, 0f, velocity).toHapticPattern(haptics = haptics)
        frames.advance(count = 200)
        knob.value shouldBe 0f
        executor.asyncPlaybacks.last().isActive shouldBe true
      }
    }

    test("the system duration scale stretches the haptics with the animation") {
      runTest {
        val frames = Frames(this)
        val executor = RecordingHapticExecutor()
        val knob = Animatable(0f)
        val job = launch(frames.clock + durationScale(2f)) {
          knob.animateToWithHaptics(100f, executor, tween(96)) { onSettle { transient() } }
        }
        runCurrent()
        frames.advance(count = 12)
        job.isCompleted shouldBe false
        frames.advance(count = 1)
        job.isCompleted shouldBe true
        executor.asyncPlaybacks.single().pattern.startTimes() shouldContainExactly listOf(12L * Frames.INTERVAL_MS)
      }
    }

    test("a duration scale of zero jumps to the target without haptics") {
      runTest {
        val frames = Frames(this)
        val executor = RecordingHapticExecutor()
        val knob = Animatable(0f)
        launch(frames.clock + durationScale(0f)) {
          knob.animateToWithHaptics(100f, executor) {
            onCrossing(50f) { transient() }
            onSettle { transient() }
          }
        }
        runCurrent()
        frames.advance(count = 1)
        knob.value shouldBe 100f
        executor.asyncPlaybacks.shouldBeEmpty()
      }
    }

    test("an animation stopped by a bound keeps the crossings before it and does not settle") {
      runTest {
        val frames = Frames(this)
        val executor = RecordingHapticExecutor()
        val knob = Animatable(0f).apply { updateBounds(upperBound = 60f) }
        val result = async(frames.clock) {
          knob.animateToWithHaptics(100f, executor, tween(100, easing = LinearEasing)) {
            onCrossing(30.5f) { transient() }
            onCrossing(60f) { transient() }
            onCrossing(80f) { transient() }
            onSettle { transient() }
          }
        }
        runCurrent()
        frames.advance(count = 10)
        result.await().endReason shouldBe AnimationEndReason.BoundReached
        executor.asyncPlaybacks.single().pattern.startTimes() shouldContainExactly listOf(31L)
        executor.asyncPlaybacks.single().isActive shouldBe true
      }
    }

    test("a bound added during the animation stops the haptics that no longer apply") {
      runTest {
        val frames = Frames(this)
        val executor = RecordingHapticExecutor()
        val knob = Animatable(0f)
        launch(frames.clock) { knob.animateToWithHaptics(100f, executor, tween(100)) { onSettle { transient() } } }
        runCurrent()
        frames.advance(count = 2)
        knob.updateBounds(upperBound = 60f)
        frames.advance(count = 10)
        knob.value shouldBe 60f
        executor.asyncPlaybacks.single().isActive shouldBe false
      }
    }

    test("a playback that cannot start does not break the animation") {
      runTest {
        val frames = Frames(this)
        val released = object : HapticExecutor by RecordingHapticExecutor() {
          override fun executeAsync(pattern: HapticPattern): HapticHandle = error("released")
        }
        val knob = Animatable(0f)
        launch(frames.clock) { knob.animateToWithHaptics(100f, released, tween(50)) { onSettle { transient() } } }
        runCurrent()
        frames.advance(count = 10)
        knob.value shouldBe 100f
      }
    }

    test("an infinite animation is rejected before it starts") {
      runTest {
        val executor = RecordingHapticExecutor()
        shouldThrow<IllegalArgumentException> {
          Animatable(0f).animateToWithHaptics(1f, executor, infiniteRepeatable(tween(100))) { onSettle { transient() } }
        }
        executor.asyncPlaybacks.shouldBeEmpty()
      }
    }
  })

@OptIn(ExperimentalCoroutinesApi::class)
private class Frames(private val scope: TestScope) {
  val clock = BroadcastFrameClock()
  private var timeMs = 1_000L

  fun advance(count: Int) = repeat(count) {
    clock.sendFrame(timeMs * 1_000_000L)
    timeMs += INTERVAL_MS
    scope.runCurrent()
  }

  companion object {
    const val INTERVAL_MS = 16L
  }
}

@OptIn(ExperimentalCoroutinesApi::class)
private fun interruptedBy(interrupt: suspend (Animatable<Float, *>, Job) -> Unit) = runTest {
  val frames = Frames(this)
  val executor = RecordingHapticExecutor()
  val knob = Animatable(0f)
  val job = launch(frames.clock) { knob.animateToWithHaptics(100f, executor, tween(300)) { onSettle { transient() } } }
  runCurrent()
  frames.advance(count = 3)
  executor.asyncPlaybacks.shouldHaveSize(1)
  executor.asyncPlaybacks.single().isActive shouldBe true

  launch(frames.clock) { interrupt(knob, job) }
  runCurrent()
  job.isCancelled shouldBe true
  executor.asyncPlaybacks.single().isActive shouldBe false
  frames.advance(count = 10)
}

private fun durationScale(factor: Float) = object : MotionDurationScale {
  override val scaleFactor: Float = factor
}

private fun HapticPattern.startTimes(): List<Long> = events.map { it.startTimeMs }
