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
import android.media.AudioAttributes
import android.os.Build
import android.os.VibrationAttributes
import android.os.Vibrator
import androidx.test.core.app.ApplicationProvider
import io.github.compose.jindong.core.ExperimentalJindongApi
import io.github.compose.jindong.core.HapticManager
import io.github.compose.jindong.core.dsl.buildHapticPattern
import io.github.compose.jindong.core.ms
import io.kotest.matchers.shouldBe
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowVibrator
import org.robolectric.util.ReflectionHelpers

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Build.VERSION_CODES.O, Build.VERSION_CODES.S_V2, Build.VERSION_CODES.TIRAMISU, Build.VERSION_CODES.BAKLAVA])
class AndroidHapticUsageTest {
  private lateinit var context: Context
  private lateinit var vibrator: ShadowVibrator
  private val pattern = buildHapticPattern {
    repeat(3) {
      haptic(10_000.ms)
      delay(100.ms)
    }
  }

  private val expected = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
    mapOf(
      HapticUsage.Touch to VibrationAttributes.USAGE_TOUCH,
      HapticUsage.Media to VibrationAttributes.USAGE_MEDIA,
      HapticUsage.Alarm to VibrationAttributes.USAGE_ALARM,
      HapticUsage.Notification to VibrationAttributes.USAGE_NOTIFICATION,
      HapticUsage.Ringtone to VibrationAttributes.USAGE_RINGTONE,
    )
  } else {
    mapOf(
      HapticUsage.Touch to AudioAttributes.USAGE_ASSISTANCE_SONIFICATION,
      HapticUsage.Media to AudioAttributes.USAGE_MEDIA,
      HapticUsage.Alarm to AudioAttributes.USAGE_ALARM,
      HapticUsage.Notification to AudioAttributes.USAGE_NOTIFICATION,
      HapticUsage.Ringtone to AudioAttributes.USAGE_NOTIFICATION_RINGTONE,
    )
  }

  @Before
  fun setup() {
    context = ApplicationProvider.getApplicationContext()
    vibrator = shadowOf(context.getSystemService(Vibrator::class.java))
    resetManager()
  }

  @After
  fun resetManager() {
    HapticManager.release()
    ReflectionHelpers.setStaticField(HapticManager::class.java, "playbackUsage", HapticUsage.Touch)
  }

  @Test
  fun `the default usage is touch for an executor and the manager`() {
    createHapticExecutor(context).executeAsync(pattern).cancel()
    lastVibration() shouldBe expected.getValue(HapticUsage.Touch)
    ShadowVibrator.reset()
    HapticManager.initialize(context)
    HapticManager.executeAsync(pattern).cancel()
    lastVibration() shouldBe expected.getValue(HapticUsage.Touch)
  }

  @Test
  fun `each usage reaches the vibrator`() {
    HapticUsage.entries.associateWith { usage ->
      createHapticExecutor(context, usage).executeAsync(pattern).cancel()
      lastVibration()
    } shouldBe expected
  }

  @OptIn(ExperimentalJindongApi::class)
  @Test
  fun `the realtime player uses the usage of its executor`() {
    val executor = createHapticExecutor(context, HapticUsage.Alarm)
    executor.createPlayer().start(0.5f)
    lastVibration() shouldBe expected.getValue(HapticUsage.Alarm)
    executor.release()
  }

  @Test
  fun `manager usage set before the first haptic applies and survives release`() {
    HapticManager.setUsage(HapticUsage.Alarm)
    HapticManager.initialize(context)
    HapticManager.executeAsync(pattern).cancel()
    lastVibration() shouldBe expected.getValue(HapticUsage.Alarm)

    HapticManager.release()
    ShadowVibrator.reset()
    HapticManager.initialize(context)
    HapticManager.executeAsync(pattern).cancel()
    lastVibration() shouldBe expected.getValue(HapticUsage.Alarm)
  }

  @Test
  fun `changing the manager usage keeps the haptic in progress and applies to the next one`() {
    HapticManager.setUsage(HapticUsage.Touch)
    HapticManager.initialize(context)
    val first = HapticManager.executeAsync(pattern)

    HapticManager.setUsage(HapticUsage.Notification)
    first.isActive shouldBe true
    vibrator.isVibrating shouldBe true
    vibrator.isCancelled shouldBe false
    lastVibration() shouldBe expected.getValue(HapticUsage.Touch)

    val second = HapticManager.executeAsync(pattern)
    first.isActive shouldBe false
    second.isActive shouldBe true
    lastVibration() shouldBe expected.getValue(HapticUsage.Notification)

    HapticManager.cancel()
    second.isActive shouldBe false
    vibrator.isVibrating shouldBe false
  }

  @Test
  fun `a new haptic stops the one of another executor because Android could reject it`() {
    val alarm = createHapticExecutor(context, HapticUsage.Alarm)
    alarm.executeAsync(pattern)
    vibrator.isCancelled shouldBe false
    val touch = createHapticExecutor(context, HapticUsage.Touch).executeAsync(pattern)
    vibrator.isCancelled shouldBe true
    alarm.release()
    vibrator.isVibrating shouldBe true
    touch.cancel()
    vibrator.isVibrating shouldBe false
  }

  /** The `VibrationAttributes` usage on API 33 and later, otherwise the `AudioAttributes` usage. */
  private fun lastVibration(): Int {
    (vibrator.milliseconds > 0 || vibrator.pattern?.isNotEmpty() == true) shouldBe true
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return vibrator.audioAttributesFromLastVibration?.usage ?: 0
    val attributes = vibrator.vibrationAttributesFromLastVibration as VibrationAttributes
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) return attributes.usage
    // Android 12 converts AudioAttributes before the shadow sees them but keeps the original usage.
    return ReflectionHelpers.callInstanceMethod<Int>(attributes, "getAudioUsage")
  }
}
