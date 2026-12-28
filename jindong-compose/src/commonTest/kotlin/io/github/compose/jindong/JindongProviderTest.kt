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

package io.github.compose.jindong

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runComposeUiTest
import io.github.compose.jindong.core.executor.AndroidHapticUsage
import io.github.compose.jindong.core.executor.HapticExecutor
import io.github.compose.jindong.core.executor.HapticHandle
import io.github.compose.jindong.core.model.HapticPattern
import io.github.compose.jindong.core.ms
import io.github.compose.jindong.dsl.Haptic
import io.github.compose.jindong.executor.LocalHapticExecutor
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.awaitCancellation

class JindongProviderTest :
  FunSpec({
    test("key changes and composition exit cancel the suspended playback") {
      runComposeUiTest {
        val executor = ReleasingExecutor()
        val trigger = mutableStateOf(0)
        val visible = mutableStateOf(true)
        setContent {
          CompositionLocalProvider(LocalHapticExecutor provides executor) {
            if (visible.value) Jindong(trigger.value) { Haptic(1000.ms) }
          }
        }
        waitForIdle()
        trigger.value = 1
        waitForIdle()
        val startsBeforeReplacement = executor.starts
        val cancellationsBeforeReplacement = executor.cancellations
        trigger.value = 2
        waitForIdle()
        executor.starts shouldBe startsBeforeReplacement + 1
        executor.cancellations shouldBe cancellationsBeforeReplacement + 1
        visible.value = false
        waitForIdle()
        executor.cancellations shouldBe cancellationsBeforeReplacement + 2
      }
    }
    test("playback and release failures do not crash the composition and later keys still play") {
      runComposeUiTest {
        val executor = FailingExecutor()
        val trigger = mutableStateOf(0)
        val visible = mutableStateOf(true)
        setContent {
          if (visible.value) {
            ProvideHapticExecutor(executor) {
              Jindong(trigger.value, playOnInitialComposition = true) { Haptic(10.ms) }
            }
          }
        }
        waitForIdle()
        executor.starts shouldBe 1
        trigger.value = 1
        waitForIdle()
        executor.starts shouldBe 2
        visible.value = false
        waitForIdle()
        executor.releases shouldBe 1
      }
    }
    test("replacement disposes the previous executor and exit disposes the current one") {
      runComposeUiTest {
        val first = ReleasingExecutor()
        val second = ReleasingExecutor()
        val current = mutableStateOf<HapticExecutor>(first)
        val visible = mutableStateOf(true)
        setContent {
          if (visible.value) ProvideHapticExecutor(current.value) { }
        }
        waitForIdle()
        first.releases shouldBe 0
        current.value = second
        waitForIdle()
        first.releases shouldBe 1
        second.releases shouldBe 0
        visible.value = false
        waitForIdle()
        first.releases shouldBe 1
        second.releases shouldBe 1
      }
    }
    test("changing the provider usage replaces the executor and keeps the content") {
      runComposeUiTest {
        val usage = mutableStateOf(AndroidHapticUsage.Touch)
        val recompositions = mutableStateOf(0)
        val executors = mutableListOf<HapticExecutor>()
        var contentEntries = 0
        setContent {
          recompositions.value
          JindongProvider(androidUsage = usage.value) {
            val executor = LocalHapticExecutor.current
            SideEffect { if (executors.lastOrNull() !== executor) executors += executor }
            LaunchedEffect(Unit) { contentEntries++ }
          }
        }
        waitForIdle()
        recompositions.value++
        waitForIdle()
        executors.size shouldBe 1
        usage.value = AndroidHapticUsage.Alarm
        waitForIdle()
        executors.size shouldBe 2
        contentEntries shouldBe 1
        shouldThrow<IllegalStateException> { executors.first().executeAsync(HapticPattern(emptyList())) }
      }
    }
  })

private class FailingExecutor : HapticExecutor {
  var starts = 0
  var releases = 0
  override val isSupported = true
  override suspend fun execute(pattern: HapticPattern) {
    starts++
    error("native start failed")
  }
  override fun executeAsync(pattern: HapticPattern): HapticHandle = error("unused")
  override fun release() {
    releases++
    error("native release failed")
  }
}

private class ReleasingExecutor : HapticExecutor {
  var releases = 0
  var starts = 0
  var cancellations = 0
  override val isSupported = true
  override suspend fun execute(pattern: HapticPattern) {
    starts++
    try {
      awaitCancellation()
    } finally {
      cancellations++
    }
  }
  override fun executeAsync(pattern: HapticPattern): HapticHandle = error("unused")
  override fun release() {
    releases++
  }
}
