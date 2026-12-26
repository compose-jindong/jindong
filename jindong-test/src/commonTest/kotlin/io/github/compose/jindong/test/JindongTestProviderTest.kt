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
@file:OptIn(ExperimentalTestApi::class)

package io.github.compose.jindong.test

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runComposeUiTest
import io.github.compose.jindong.Jindong
import io.github.compose.jindong.JindongProvider
import io.github.compose.jindong.core.dsl.buildHapticPattern
import io.github.compose.jindong.core.executor.HapticCapabilities
import io.github.compose.jindong.core.model.HapticIntensity
import io.github.compose.jindong.core.ms
import io.github.compose.jindong.dsl.Haptic
import io.github.compose.jindong.rememberHapticCapabilities
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class JindongTestProviderTest : ComposeUiTestEnvironment() {
  private val pulse = buildHapticPattern { haptic(100.ms, HapticIntensity.STRONG) }

  @Test
  fun recordsWhatTheContentPlays() = runComposeUiTest {
    val haptics = RecordingHapticExecutor()
    val trigger = mutableStateOf(0)
    setContent {
      JindongTestProvider(haptics) {
        Jindong(trigger.value) { Haptic(100.ms, HapticIntensity.STRONG) }
      }
    }
    waitForIdle()
    assertEquals(emptyList(), haptics.playedPatterns)
    trigger.value = 1
    waitForIdle()
    assertEquals(listOf(pulse), haptics.playedPatterns)
  }

  @Test
  fun recordsInsideTheAppsOwnProviderAcrossReentry() = runComposeUiTest {
    val haptics = RecordingHapticExecutor()
    val visible = mutableStateOf(true)
    setContent {
      JindongTestProvider(haptics) {
        if (visible.value) {
          JindongProvider {
            Jindong(Unit, playOnInitialComposition = true) { Haptic(100.ms, HapticIntensity.STRONG) }
          }
        }
      }
    }
    waitForIdle()
    visible.value = false
    waitForIdle()
    visible.value = true
    waitForIdle()
    assertEquals(listOf(pulse, pulse), haptics.playedPatterns)
  }

  @Test
  fun playbackFollowsTheComposeTestClock() = runComposeUiTest {
    mainClock.autoAdvance = false
    val haptics = RecordingHapticExecutor(finishesImmediately = false)
    val visible = mutableStateOf(true)
    setContent {
      JindongTestProvider(haptics) {
        if (visible.value) Jindong(Unit, playOnInitialComposition = true) { Haptic(100.ms, HapticIntensity.STRONG) }
      }
    }
    mainClock.advanceTimeBy(200)
    visible.value = false
    waitForIdle()
    mainClock.advanceTimeBy(100)
    assertEquals(emptyList(), haptics.cancelledPatterns)

    visible.value = true
    waitForIdle()
    mainClock.advanceTimeBy(50)
    visible.value = false
    waitForIdle()
    mainClock.advanceTimeBy(50)
    assertEquals(listOf(pulse, pulse), haptics.playedPatterns)
    assertEquals(listOf(pulse), haptics.cancelledPatterns)
  }

  @Test
  fun aNestedProviderDoesNotReleaseTheRecorder() = runComposeUiTest {
    val haptics = RecordingHapticExecutor(finishesImmediately = false)
    val visible = mutableStateOf(true)
    setContent {
      JindongTestProvider(haptics) { if (visible.value) JindongProvider { } }
    }
    waitForIdle()
    haptics.executeAsync(pulse)
    visible.value = false
    waitForIdle()
    assertEquals(emptyList(), haptics.cancelledPatterns)
  }

  @Test
  fun exposesTheConfiguredCapabilities() = runComposeUiTest {
    var capabilities: HapticCapabilities? = null
    setContent {
      JindongTestProvider(RecordingHapticExecutor(isSupported = false)) {
        JindongProvider { capabilities = rememberHapticCapabilities() }
      }
    }
    waitForIdle()
    val actual = assertNotNull(capabilities)
    assertEquals(false, actual.isSupported)
    assertEquals(false, actual.hasAmplitudeControl)
  }
}
