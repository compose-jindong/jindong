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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runComposeUiTest
import io.github.compose.jindong.core.dsl.buildHapticPattern
import io.github.compose.jindong.core.executor.HapticExecutor
import io.github.compose.jindong.core.executor.HapticHandle
import io.github.compose.jindong.core.model.HapticPattern
import io.github.compose.jindong.core.ms
import io.github.compose.jindong.dsl.Clip
import io.github.compose.jindong.dsl.Delay
import io.github.compose.jindong.dsl.Haptic
import io.github.compose.jindong.dsl.Parallel
import io.github.compose.jindong.dsl.Repeat
import io.github.compose.jindong.dsl.RepeatForever
import io.github.compose.jindong.dsl.RepeatWithIndex
import io.github.compose.jindong.dsl.Sequence
import io.github.compose.jindong.dsl.Transient
import io.github.compose.jindong.executor.RecordingHapticExecutor
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import kotlinx.coroutines.awaitCancellation

class RepeatForeverTest :
  FunSpec({
    test("compiles to the same pattern as the core DSL") {
      compilePattern {
        Haptic(100.ms)
        RepeatForever {
          Repeat(2) { Haptic(50.ms) }
          Delay(600.ms)
        }
      } shouldBe buildHapticPattern {
        haptic(100.ms)
        repeatForever {
          repeat(2) { haptic(50.ms) }
          delay(600.ms)
        }
      }
    }

    test("misuse fails when the pattern is compiled") {
      val endless = buildHapticPattern { repeatForever { haptic(10.ms) } }
      mapOf<String, @Composable JindongScope.() -> Unit>(
        "nothing can come after it" to {
          RepeatForever { Haptic(10.ms) }
          Haptic(10.ms)
        },
        "inside Repeat" to { Repeat(2) { RepeatForever { Haptic(10.ms) } } },
        "inside Sequence or RepeatWithIndex" to { RepeatWithIndex(1) { RepeatForever { Haptic(10.ms) } } },
        "inside Sequence" to { Sequence { Clip(endless) } },
        "inside Parallel" to { Parallel { RepeatForever { Haptic(10.ms) } } },
        "inside another RepeatForever" to { RepeatForever { RepeatForever { Haptic(10.ms) } } },
        "duration above zero" to { RepeatForever { Transient() } },
        "at least 1 ms" to {
          Transient()
          RepeatForever { Haptic(10.ms) }
        },
      ).forEach { (message, content) ->
        shouldThrow<IllegalArgumentException> { compilePattern(content = content) }.message!! shouldContain message
      }
    }

    test("leaving composition or changing a key stops the endless playback") {
      runComposeUiTest {
        val executor = SuspendingHapticExecutor()
        val ringing = mutableStateOf(true)
        val key = mutableStateOf(0)
        setContent {
          ProvideHapticExecutor(executor) {
            if (ringing.value) {
              Jindong(key.value, playOnInitialComposition = true) {
                RepeatForever {
                  Haptic(400.ms)
                  Delay(600.ms)
                }
              }
            }
          }
        }

        waitForIdle()
        executor.active shouldBe 1
        executor.started shouldBe 1
        key.value++
        waitForIdle()
        executor.active shouldBe 1
        executor.started shouldBe 2
        ringing.value = false
        waitForIdle()
        executor.active shouldBe 0
      }
    }
  })

/** Plays an endless pattern the way real executors do: until its coroutine is cancelled. */
private class SuspendingHapticExecutor : HapticExecutor {
  override val isSupported: Boolean = true
  var started = 0
  var active = 0

  override suspend fun execute(pattern: HapticPattern) {
    if (!pattern.isEndless) return
    started++
    active++
    try {
      awaitCancellation()
    } finally {
      active--
    }
  }

  override fun executeAsync(pattern: HapticPattern): HapticHandle = RecordingHapticExecutor.RecordedPlayback(pattern)

  override fun release() = Unit
}
