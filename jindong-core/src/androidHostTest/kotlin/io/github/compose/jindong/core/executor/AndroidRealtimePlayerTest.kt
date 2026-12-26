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

import android.content.Context
import android.os.Build
import android.os.Vibrator
import androidx.test.core.app.ApplicationProvider
import io.github.compose.jindong.core.ExperimentalJindongApi
import io.github.compose.jindong.core.dsl.buildHapticPattern
import io.github.compose.jindong.core.ms
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.testTimeSource
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowVibrator

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Build.VERSION_CODES.O])
@OptIn(ExperimentalCoroutinesApi::class, ExperimentalJindongApi::class)
class AndroidRealtimePlayerTest {
  private lateinit var context: Context
  private lateinit var vibrator: ShadowVibrator
  private val pattern = buildHapticPattern { haptic(1000.ms) }

  @Before
  fun setup() {
    context = ApplicationProvider.getApplicationContext()
    vibrator = shadowOf(context.getSystemService(Vibrator::class.java))
    vibrator.setHasAmplitudeControl(true)
  }

  @Test
  fun `start vibrates with a finite effect and stop ends it`() = runTest {
    val player = executor().createPlayer()
    player.start(0.5f)
    vibrator.isVibrating shouldBe true
    vibrator.milliseconds shouldBe 15_000L
    player.stop()
    vibrator.isVibrating shouldBe false
  }

  @Test
  fun `the running effect is not replaced within 50 ms of the previous change`() = runTest {
    val player = executor().createPlayer()
    player.start(0.5f)
    player.update(0f, 0.5f)
    advanceTimeBy(50)
    vibrator.isVibrating shouldBe true
    runCurrent()
    vibrator.isVibrating shouldBe false
    player.update(0.5f, 0.5f)
    advanceTimeBy(50)
    vibrator.isVibrating shouldBe false
    runCurrent()
    vibrator.isVibrating shouldBe true
    player.stop()
  }

  @Test
  fun `zero intensity silences the vibrator while the player stays active`() = runTest {
    val player = executor().createPlayer()
    player.start(0.5f)
    player.update(0f, 0.5f)
    settle()
    vibrator.isVibrating shouldBe false
    player.isActive shouldBe true
    player.update(0.5f, 0.5f)
    settle()
    vibrator.isVibrating shouldBe true
    player.stop()
    vibrator.isVibrating shouldBe false
  }

  @Test
  fun `the player and patterns of one executor replace each other`() = runTest {
    val executor = executor()
    val player = executor.createPlayer()
    player.start(0.5f)
    val handle = executor.executeAsync(pattern)
    player.isActive shouldBe false
    player.stop()
    vibrator.isVibrating shouldBe true
    player.start(0.5f)
    handle.isActive shouldBe false
    handle.cancel()
    vibrator.isVibrating shouldBe true
    executor.release()
    vibrator.isVibrating shouldBe false
  }

  @Test
  fun `an update yields to a newer effect from another executor`() = runTest {
    val player = executor().createPlayer()
    player.start(0.5f)
    val newer = executor().executeAsync(pattern)
    val newerWaveform = vibrator.pattern
    player.update(1f, 0.5f)
    settle()
    player.isActive shouldBe false
    player.failure shouldBe null
    vibrator.isVibrating shouldBe true
    vibrator.pattern shouldBe newerWaveform
    newer.isActive shouldBe true
  }

  @Test
  fun `a silent player does not stop an effect from another executor`() = runTest {
    executor().executeAsync(pattern)
    val player = executor().createPlayer()
    player.start(0f)
    player.stop()
    vibrator.isVibrating shouldBe true
  }

  @Test
  fun `a device without a vibrator leaves the player inactive`() = runTest {
    vibrator.setHasVibrator(false)
    val player = executor().createPlayer()
    player.start(1f)
    player.isActive shouldBe false
    vibrator.isVibrating shouldBe false
  }

  private fun TestScope.executor() = DefaultAndroidHapticExecutor(context, testTimeSource, StandardTestDispatcher(testScheduler))

  private fun TestScope.settle() {
    advanceTimeBy(100)
    runCurrent()
  }
}
