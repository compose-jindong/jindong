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
@file:OptIn(ExperimentalTestApi::class, ExperimentalJindongApi::class)

package io.github.compose.jindong

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runComposeUiTest
import io.github.compose.jindong.core.ExperimentalJindongApi
import io.github.compose.jindong.core.executor.HapticExecutor
import io.github.compose.jindong.core.executor.HapticHandle
import io.github.compose.jindong.core.executor.HapticPlayer
import io.github.compose.jindong.core.model.HapticPattern
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class RememberHapticPlayerTest :
  FunSpec({
    test("leaving composition stops the player and a later start does nothing") {
      runComposeUiTest {
        val executor = PlayerExecutor()
        val visible = mutableStateOf(true)
        val recompositions = mutableStateOf(0)
        lateinit var player: HapticPlayer
        setContent {
          ProvideHapticExecutor(executor) {
            recompositions.value
            if (visible.value) player = rememberHapticPlayer()
          }
        }
        waitForIdle()
        player.start(0.5f)
        recompositions.value++
        waitForIdle()
        executor.players.size shouldBe 1
        player.isActive shouldBe true
        visible.value = false
        waitForIdle()
        player.isActive shouldBe false
        player.start(0.5f)
        player.isActive shouldBe false
      }
    }

    test("replacing the executor stops the old player and provides a new one") {
      runComposeUiTest {
        val first = PlayerExecutor()
        val second = PlayerExecutor()
        val current = mutableStateOf<HapticExecutor>(first)
        lateinit var player: HapticPlayer
        setContent {
          ProvideHapticExecutor(current.value) { player = rememberHapticPlayer() }
        }
        waitForIdle()
        val old = player
        old.start(0.5f)
        current.value = second
        waitForIdle()
        first.players.single().isActive shouldBe false
        player.start(0.5f)
        second.players.single().isActive shouldBe true
        old.start(0.5f)
        first.players.single().isActive shouldBe false
      }
    }

    test("a player that fails to stop does not crash the composition") {
      runComposeUiTest {
        val visible = mutableStateOf(true)
        setContent {
          ProvideHapticExecutor(PlayerExecutor(failStop = true)) {
            if (visible.value) rememberHapticPlayer()
          }
        }
        waitForIdle()
        visible.value = false
        waitForIdle()
      }
    }
  })

private class PlayerExecutor(private val failStop: Boolean = false) : HapticExecutor {
  val players = mutableListOf<HapticPlayer>()
  override val isSupported = true
  override suspend fun execute(pattern: HapticPattern) = Unit
  override fun executeAsync(pattern: HapticPattern): HapticHandle = error("unused")
  override fun createPlayer(): HapticPlayer = RecordingPlayer(failStop).also { players += it }
  override fun release() = Unit
}

private class RecordingPlayer(private val failStop: Boolean) : HapticPlayer {
  override var isActive = false
  override fun start(intensity: Float, sharpness: Float) {
    isActive = true
  }
  override fun update(intensity: Float, sharpness: Float) = Unit
  override fun stop() {
    check(!failStop) { "native stop failed" }
    isActive = false
  }
}
