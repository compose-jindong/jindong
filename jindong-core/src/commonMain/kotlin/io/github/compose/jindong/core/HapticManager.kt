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
package io.github.compose.jindong.core

import io.github.compose.jindong.core.dsl.HapticPatternScope
import io.github.compose.jindong.core.dsl.buildHapticPattern
import io.github.compose.jindong.core.executor.AndroidHapticUsage
import io.github.compose.jindong.core.executor.HapticExecutor
import io.github.compose.jindong.core.executor.HapticHandle
import io.github.compose.jindong.core.executor.HapticPlaybackDiagnostics
import io.github.compose.jindong.core.executor.HapticSettings
import io.github.compose.jindong.core.executor.SettingsHapticExecutor
import io.github.compose.jindong.core.executor.createHapticExecutor
import io.github.compose.jindong.core.model.HapticPattern
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.time.TimeSource

/**
 * Singleton manager for haptic pattern execution.
 *
 * [HapticManager] provides a convenient way to play haptic patterns without
 * manually managing executor lifecycle. It automatically:
 * - Initializes the platform-specific executor on first use
 * - Cancels any ongoing vibration when starting a new pattern
 * - Provides thread-safe pattern execution via Mutex
 *
 * ## Usage
 *
 * ### With existing pattern
 * ```kotlin
 * val pattern = buildHapticPattern {
 *     haptic(100.ms)
 *     delay(50.ms)
 *     haptic(100.ms)
 * }
 *
 * // Suspend function - waits for completion
 * pattern.play()
 *
 * // Or fire-and-forget
 * pattern.playAsync()
 * ```
 *
 * ### Inline pattern execution
 * ```kotlin
 * playHaptic {
 *     haptic(100.ms)
 *     delay(50.ms)
 *     haptic(100.ms, HapticIntensity.STRONG)
 * }
 * ```
 *
 * ## Platform Setup
 *
 * ### Android
 * The context is automatically obtained via [JindongInitializer] ContentProvider.
 * No manual setup is required for most apps.
 *
 * For manual initialization (e.g., in multi-process apps):
 * ```kotlin
 * HapticManager.initialize(applicationContext)
 * ```
 *
 * ### iOS
 * No setup required. The executor is created automatically.
 *
 * @see buildHapticPattern
 * @see play
 * @see playAsync
 * @see playHaptic
 */
object HapticManager {

  private val executionMutex = Mutex()
  private val stateMutex = Mutex()
  private var executor: SettingsHapticExecutor? = null
  private var settings = HapticSettings()
  private var currentHandle: HapticHandle? = null
  private var playbackUsage: AndroidHapticUsage = AndroidHapticUsage.Touch

  /**
   * Initializes the HapticManager with the given context.
   *
   * On Android, this is typically called automatically by [JindongInitializer].
   * Call this manually only if automatic initialization doesn't work (e.g., multi-process apps).
   *
   * On iOS, this is a no-op as no context is needed.
   *
   * @param context Platform-specific context (Android: Context, iOS: null)
   */
  fun initialize(context: Any? = null) {
    withStateLockBlocking {
      if (executor == null) {
        executor = SettingsHapticExecutor(createHapticExecutor(context, playbackUsage), settings)
      }
    }
  }

  /**
   * Sets what the haptics are for on Android. The default is [AndroidHapticUsage.Touch].
   *
   * You can call this before or after the first haptic. It applies to haptics that start later, does
   * not interrupt one in progress, and stays set after [release]. It has no effect on iOS.
   */
  fun setAndroidUsage(usage: AndroidHapticUsage) {
    withStateLockBlocking {
      playbackUsage = usage
      executor?.setUsage(usage)
    }
  }

  /**
   * Returns whether haptic feedback is supported on this device.
   *
   * @return true if haptic feedback is supported
   * @throws IllegalStateException if HapticManager is not initialized
   */
  val isSupported: Boolean
    get() = withStateLockBlocking {
      getOrCreateExecutorLocked().isSupported
    }

  /**
   * Whether patterns vibrate. Defaults to true.
   *
   * Setting this to false stops the motor at once. Playback keeps its timing: [execute] still
   * returns after the pattern's logical duration, and a [HapticHandle] stays active until then.
   * [diagnose] reports [io.github.compose.jindong.core.executor.HapticPlaybackBackend.SILENT].
   * Setting it back to true applies from the next playback and replays nothing.
   *
   * [isSupported] still describes the device. The value survives [release] but is not persisted,
   * and it does not affect `JindongProvider`, which has its own settings.
   */
  var isEnabled: Boolean
    get() = withStateLockBlocking { settings.isEnabled }
    set(value) = updateSettings { it.copy(isEnabled = value) }

  /**
   * Multiplier for the intensity and intensity curves of every pattern. Defaults to 1; 0 is silent.
   *
   * A change applies from the next playback. The value survives [release] but is not persisted, and
   * it does not affect `JindongProvider`, which has its own settings.
   *
   * @throws IllegalArgumentException if set to NaN or a value outside 0..1
   */
  var intensityScale: Float
    get() = withStateLockBlocking { settings.intensityScale }
    set(value) = updateSettings { it.copy(intensityScale = value) }

  /** Returns the selected playback path and approximations without starting [pattern]. */
  fun diagnose(pattern: HapticPattern): HapticPlaybackDiagnostics = withStateLockBlocking {
    getOrCreateExecutorLocked().diagnose(pattern)
  }

  /**
   * Executes the given pattern. This is a suspend function that waits for completion.
   *
   * Any ongoing vibration is automatically cancelled before starting the new pattern. Suspending calls
   * play one after another. An endless pattern plays until this call is cancelled, [cancel] or
   * [release] runs, or any later playback replaces it.
   *
   * @param pattern The haptic pattern to execute
   */
  suspend fun execute(pattern: HapticPattern) {
    if (pattern.isEndless) {
      // Waiting inside the mutex would block every later execute() forever instead of letting it take over.
      val handle = executionMutex.withLock { start(pattern) }
      awaitAndStop(handle, ENDLESS_POLL_INTERVAL_MS)
    } else {
      executionMutex.withLock { awaitAndStop(start(pattern), COMPLETION_POLL_INTERVAL_MS) }
    }
  }

  /** Keeps the owned handle reachable by cancel() and executeAsync() while the caller waits. */
  private suspend fun start(pattern: HapticPattern): HapticHandle = withStateLock {
    currentHandle?.cancel()
    val handle = getOrCreateExecutorLocked().executeAsync(pattern)
    currentHandle = handle
    handle
  }

  private suspend fun awaitAndStop(handle: HapticHandle, pollIntervalMs: Long) {
    var failure: Throwable? = null
    try {
      awaitCompletion(handle, pollIntervalMs)
    } catch (error: Throwable) {
      failure = error
      throw error
    } finally {
      // Stop the motor and clear the slot on normal end, cancellation, or a takeover by another
      // caller. clearHandleIfCurrent guards against wiping a handle a newer call already installed.
      withContext(NonCancellable) {
        try {
          handle.cancel()
        } catch (cleanupError: Throwable) {
          if (failure == null) throw cleanupError
          if (failure !== cleanupError) failure.addSuppressed(cleanupError)
        } finally {
          clearHandleIfCurrent(handle)
        }
      }
    }
  }

  /**
   * Executes the given pattern asynchronously (fire-and-forget).
   *
   * Any ongoing vibration is automatically cancelled before starting the new pattern.
   *
   * @param pattern The haptic pattern to execute
   * @return A [HapticHandle] for cancelling the execution
   */
  fun executeAsync(pattern: HapticPattern): HapticHandle = withStateLockBlocking {
    // Shares currentHandle with execute(), so an executeAsync landing mid-execute cancels the
    // in-flight handle here before starting its own, so the two paths never overlap.
    currentHandle?.cancel()
    val handle = getOrCreateExecutorLocked().executeAsync(pattern)
    currentHandle = handle
    handle
  }

  /**
   * Polls the platform handle until native completion, its estimated deadline, or cancellation.
   * The handle preserves trailing logical silence and exposes asynchronous native failures.
   * Each delay remains cancellable so execute() cleanup can stop playback immediately.
   */
  private suspend fun awaitCompletion(handle: HapticHandle, pollIntervalMs: Long) {
    while (handle.isActive) {
      delay(pollIntervalMs)
    }
    handle.failure?.let { throw it }
  }

  /**
   * Cancels any ongoing haptic execution.
   */
  fun cancel() {
    withStateLockBlocking {
      try {
        currentHandle?.cancel()
      } finally {
        currentHandle = null
      }
    }
  }

  /**
   * Releases resources held by the manager.
   *
   * After calling this, the manager can still be used - it will reinitialize on next use.
   * [isEnabled] and [intensityScale] keep their values.
   */
  fun release() {
    withStateLockBlocking {
      currentHandle?.cancel()
      currentHandle = null
      executor?.release()
      executor = null
    }
  }

  internal fun initializeExecutor(executor: HapticExecutor, timeSource: TimeSource = TimeSource.Monotonic) {
    withStateLockBlocking {
      this.executor = SettingsHapticExecutor(executor, settings, timeSource)
    }
  }

  private fun updateSettings(transform: (HapticSettings) -> HapticSettings) = withStateLockBlocking {
    settings = transform(settings)
    executor?.settings = settings
  }

  // Clears currentHandle only when it still points at [handle]. execute()'s cleanup must not wipe a
  // handle that a newer execute/executeAsync already installed after taking over.
  private fun clearHandleIfCurrent(handle: HapticHandle) {
    withStateLockBlocking {
      if (currentHandle === handle) currentHandle = null
    }
  }

  private suspend fun <T> withStateLock(action: () -> T): T = stateMutex.withLock { action() }

  private fun <T> withStateLockBlocking(action: () -> T): T = runBlocking {
    stateMutex.withLock { action() }
  }

  private fun getOrCreateExecutorLocked(): HapticExecutor {
    val existing = executor
    if (existing != null) return existing

    // Try to get platform context automatically
    val context = getPlatformContext()
    val newExecutor = SettingsHapticExecutor(createHapticExecutor(context, playbackUsage), settings)
    executor = newExecutor
    return newExecutor
  }

  // Playback has no OS completion callback, so execute() polls the handle. 4ms keeps the caller's
  // resume within one frame of natural end while cancellation (a takeover) still unwinds instantly
  // at the next suspension point.
  private const val COMPLETION_POLL_INTERVAL_MS = 4L

  // An endless pattern has no natural end to catch within a frame, so wake up less often.
  private const val ENDLESS_POLL_INTERVAL_MS = 50L
}

/**
 * Executes this haptic pattern using [HapticManager].
 *
 * This is a suspend function that waits for the pattern to complete.
 * Any ongoing vibration is automatically cancelled.
 *
 * Example:
 * ```kotlin
 * val pattern = buildHapticPattern {
 *     haptic(100.ms)
 *     delay(50.ms)
 *     haptic(100.ms)
 * }
 *
 * lifecycleScope.launch {
 *     pattern.play()
 * }
 * ```
 */
suspend fun HapticPattern.play() {
  HapticManager.execute(this)
}

/**
 * Executes this haptic pattern asynchronously using [HapticManager].
 *
 * This is a fire-and-forget method that returns immediately.
 * Any ongoing vibration is automatically cancelled.
 *
 * Example:
 * ```kotlin
 * val pattern = buildHapticPattern {
 *     haptic(100.ms)
 * }
 *
 * // Fire and forget
 * val handle = pattern.playAsync()
 *
 * // Optionally cancel later
 * handle.cancel()
 * ```
 *
 * @return A [HapticHandle] for cancelling the execution
 */
fun HapticPattern.playAsync(): HapticHandle = HapticManager.executeAsync(this)

/**
 * Builds and executes a haptic pattern inline.
 *
 * This is a convenience function that combines [buildHapticPattern] and [play].
 *
 * Example:
 * ```kotlin
 * lifecycleScope.launch {
 *     playHaptic {
 *         haptic(100.ms)
 *         delay(50.ms)
 *         haptic(100.ms, HapticIntensity.STRONG)
 *     }
 * }
 * ```
 *
 * @param block The DSL block for defining the pattern
 */
suspend fun playHaptic(block: HapticPatternScope.() -> Unit) {
  val pattern = buildHapticPattern(block)
  pattern.play()
}

/**
 * Platform-specific function to get the application context.
 *
 * - Android: Returns the application Context from [JindongInitializer]
 * - iOS: Returns null (no context needed)
 */
internal expect fun getPlatformContext(): Any?
