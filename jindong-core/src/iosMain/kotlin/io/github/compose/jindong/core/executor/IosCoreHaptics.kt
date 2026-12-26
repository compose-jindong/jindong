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

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCObjectVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value
import platform.CoreHaptics.CHHapticEngine
import platform.CoreHaptics.CHHapticPattern
import platform.Foundation.NSError

/** The Core Haptics calls the executor needs, replaceable in tests because simulators have no haptics. */
internal interface IosHapticDriver {
  val supportsHaptics: Boolean

  /** Returns a stopped engine, or null when it cannot be created. */
  fun createEngine(): IosHapticEngine?
}

internal interface IosHapticEngine {
  /** Called when the system stops or resets the engine, but not for [dispose]. */
  var onStopped: () -> Unit

  /** Blocks until the engine has started and returns whether it did. */
  fun start(): Boolean

  /** Plays [pattern] now and returns the action that stops it, or null when it cannot start. */
  fun play(pattern: CHHapticPattern): (() -> Unit)?

  fun dispose()
}

internal object CoreHapticsDriver : IosHapticDriver {
  override val supportsHaptics: Boolean by lazy { CHHapticEngine.capabilitiesForHardware().supportsHaptics() }

  override fun createEngine(): IosHapticEngine? = memScoped {
    val error = alloc<ObjCObjectVar<NSError?>>()
    try {
      val engine = CHHapticEngine(error.ptr)
      if (error.value != null) null else CoreHapticsEngine(engine)
    } catch (_: NullPointerException) {
      // Kotlin throws when a failing Objective-C initializer returns nil.
      null
    }
  }
}

private class CoreHapticsEngine(private val native: CHHapticEngine) : IosHapticEngine {
  override var onStopped: () -> Unit = { }
    set(value) {
      field = value
      native.stoppedHandler = { _ -> value() }
      native.resetHandler = value
    }

  override fun start(): Boolean = memScoped {
    val error = alloc<ObjCObjectVar<NSError?>>()
    native.startAndReturnError(error.ptr) && error.value == null
  }

  override fun play(pattern: CHHapticPattern): (() -> Unit)? = memScoped {
    val error = alloc<ObjCObjectVar<NSError?>>()
    val player = native.createPlayerWithPattern(pattern, error.ptr)
    if (player == null || error.value != null) return null
    val started = player.startAtTime(0.0, error.ptr)
    if (!started || error.value != null) {
      player.stopAtTime(0.0, null)
      return null
    }
    return { player.stopAtTime(0.0, null) }
  }

  override fun dispose() {
    onStopped = { }
    native.stopWithCompletionHandler(null)
  }
}
