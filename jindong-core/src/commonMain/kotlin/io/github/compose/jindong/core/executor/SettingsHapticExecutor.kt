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

import io.github.compose.jindong.core.ExperimentalJindongApi
import io.github.compose.jindong.core.InternalJindongApi
import io.github.compose.jindong.core.model.HapticPattern
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.selects.select
import kotlin.concurrent.Volatile
import kotlin.time.TimeSource

/**
 * Applies [settings] to every playback of [delegate], which it owns and never recreates.
 *
 * Disabling mutes: it stops the motor, but every playback, running or new, still ends at its
 * pattern's logical duration, and an endless one stays active until it is stopped. While disabled, patterns do not reach [delegate].
 */
@InternalJindongApi
public class SettingsHapticExecutor(
  private val delegate: HapticExecutor,
  settings: HapticSettings = HapticSettings(),
  private val timeSource: TimeSource = TimeSource.Monotonic,
) : HapticExecutor by delegate {
  private val lock = PlaybackLock()
  private val playbacks = mutableListOf<Playback>()
  private var currentSettings = settings
  private var livePlayer: SettingsHapticPlayer? = null

  /** Disabling mutes the running playback. Every other change applies from the next playback. */
  public var settings: HapticSettings
    get() = lock.withLock { currentSettings }
    set(value) {
      var player: SettingsHapticPlayer? = null
      val muted = lock.withLock {
        currentSettings = value
        if (!value.isEnabled) player = livePlayer
        if (value.isEnabled) emptyList() else playbacks.toList()
      }
      player?.stop()
      muted.forEach { it.mute() }
    }

  /** Applies from the next playback, on platforms that distinguish usages. */
  internal fun setUsage(usage: AndroidHapticUsage) {
    (delegate as? UsageAwareExecutor)?.usage = usage
  }

  override fun diagnose(pattern: HapticPattern): HapticPlaybackDiagnostics = diagnose(pattern, settings)

  /** Diagnoses [pattern] as if [settings] were already applied. */
  public fun diagnose(pattern: HapticPattern, settings: HapticSettings): HapticPlaybackDiagnostics = if (settings.isEnabled) {
    delegate.diagnose(settings.scale(pattern))
  } else {
    HapticPlaybackDiagnostics(
      backend = HapticPlaybackBackend.SILENT,
      capabilities = HapticCapabilities(isSupported, hasAmplitudeControl),
      logicalDurationMs = pattern.durationMs,
      estimatedNativeDurationMs = 0L,
    )
  }

  override suspend fun execute(pattern: HapticPattern) {
    currentCoroutineContext().ensureActive()
    val playback = begin(pattern)
    try {
      coroutineScope {
        val logicalEnd = launch(start = CoroutineStart.UNDISPATCHED) { if (pattern.isEndless) awaitCancellation() else delay(pattern.durationMs) }
        val native = playback.audiblePattern?.let { audible ->
          async(start = CoroutineStart.UNDISPATCHED) { delegate.execute(audible) }
        }
        val muted = native == null ||
          select {
            native.onAwait { false }
            playback.muted.onAwait { true }
          }
        if (muted) {
          native?.cancel()
          select<Unit> {
            logicalEnd.onJoin { }
            playback.ended.onAwait { }
          }
        }
        logicalEnd.cancel()
      }
    } finally {
      forget(playback)
    }
  }

  override fun executeAsync(pattern: HapticPattern): HapticHandle {
    val playback = begin(pattern)
    playback.audiblePattern?.let { audible ->
      val native = try {
        delegate.executeAsync(audible)
      } catch (failure: Throwable) {
        forget(playback)
        throw failure
      }
      playback.attach(native)
    }
    return playback
  }

  /**
   * While disabled, the player does not start. Disabling stops it, and it does not resume by itself.
   * The intensity scale is read at each start.
   */
  @ExperimentalJindongApi
  override fun createPlayer(): HapticPlayer = SettingsHapticPlayer(delegate.createPlayer())

  override fun release() {
    try {
      delegate.release()
    } finally {
      val remaining = lock.withLock { playbacks.toList().also { playbacks.clear() } }
      remaining.forEach { it.ended.complete(Unit) }
    }
  }

  // The delegate replaces its own playback, but it does not know about muted ones.
  private fun begin(pattern: HapticPattern): Playback {
    var replaced = emptyList<Playback>()
    val playback = lock.withLock {
      replaced = playbacks.filter { it.muted.isCompleted }
      playbacks.removeAll { it.muted.isCompleted || !it.isActive }
      val audible = if (currentSettings.isEnabled) currentSettings.scale(pattern) else null
      Playback(pattern.durationMs.takeUnless { pattern.isEndless }, audible).also { playbacks += it }
    }
    // Completing resumes unconfined waiters inline, so do it outside the lock.
    replaced.forEach { it.ended.complete(Unit) }
    return playback
  }

  private fun endMuted() {
    val replaced = lock.withLock {
      playbacks.filter { it.muted.isCompleted }.also { playbacks -= it.toSet() }
    }
    replaced.forEach { it.ended.complete(Unit) }
  }

  private fun forget(playback: Playback) {
    lock.withLock { playbacks -= playback }
  }

  @OptIn(ExperimentalJindongApi::class)
  private inner class SettingsHapticPlayer(private val native: HapticPlayer) : HapticPlayer by native {
    @Volatile
    private var scale = 1f

    override fun start(intensity: Float, sharpness: Float) {
      if (intensity.isNaN() || sharpness.isNaN()) return
      val settings = lock.withLock {
        livePlayer = this
        currentSettings
      }
      if (!settings.isEnabled) return
      endMuted()
      scale = settings.intensityScale
      native.start(scaled(intensity), sharpness)
      // Haptics may have been disabled while the delegate was starting.
      if (!this@SettingsHapticExecutor.settings.isEnabled) native.stop()
    }

    override fun update(intensity: Float, sharpness: Float) = native.update(scaled(intensity), sharpness)

    private fun scaled(intensity: Float) = intensity.coerceIn(0f, 1f) * scale
  }

  private inner class Playback(durationMs: Long?, val audiblePattern: HapticPattern?) : HapticHandle {
    private val timeline = HandleExpiry(durationMs, timeSource)
    private var native: HapticHandle? = null
    private var stopFailure: Throwable? = null
    val ended = CompletableDeferred<Unit>()
    val muted = CompletableDeferred<Unit>().apply { if (audiblePattern == null) complete(Unit) }

    override val isActive: Boolean
      get() = when {
        ended.isCompleted -> false
        muted.isCompleted -> !timeline.isExpired
        else -> lock.withLock { native }?.isActive ?: true
      }

    override val failure: Throwable?
      get() = lock.withLock { native?.failure ?: stopFailure }

    override fun cancel() {
      ended.complete(Unit)
      lock.withLock { native }?.cancel()
    }

    fun mute() {
      if (isActive && muted.complete(Unit)) stopNative()
    }

    fun attach(handle: HapticHandle) {
      lock.withLock { native = handle }
      // Haptics may have been disabled while the delegate was starting.
      if (muted.isCompleted) stopNative()
    }

    // Reported through failure, since the caller that changes a setting cannot handle it.
    private fun stopNative() {
      try {
        lock.withLock { native }?.cancel()
      } catch (failure: Exception) {
        lock.withLock { stopFailure = failure }
      }
    }
  }
}
