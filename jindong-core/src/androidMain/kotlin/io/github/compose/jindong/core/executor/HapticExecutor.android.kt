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

import android.Manifest
import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.annotation.RequiresApi
import androidx.annotation.RequiresPermission
import io.github.compose.jindong.core.model.HapticPattern
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlin.time.TimeSource

/**
 * Android implementation of [HapticExecutor] using [VibrationEffect.createWaveform].
 *
 * Uses waveform-based vibration for all patterns (instead of `createOneShot`) because
 * certain Android devices require at least one off/gap segment in the middle of the waveform
 * to recognize and execute the vibration pattern.
 * Single-event patterns are split with a 1ms primer vibration at the end of the main vibration.
 *
 * Requires `<uses-permission android:name="android.permission.VIBRATE"/>` in AndroidManifest.xml
 */
@RequiresApi(Build.VERSION_CODES.O)
internal class DefaultAndroidHapticExecutor(
  context: Context,
  timeSource: TimeSource = TimeSource.Monotonic,
  @Volatile override var usage: AndroidHapticUsage? = null,
) : UsageAwareExecutor {

  private val sessions = PlaybackSessions(timeSource)

  private val vibrator: Vibrator = when {
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
      val vibratorManager =
        context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
      vibratorManager.defaultVibrator
    }

    else -> context.getSystemService(Vibrator::class.java)
  }

  override val isSupported: Boolean by lazy {
    vibrator.hasVibrator()
  }

  // ERM actuators round any non-zero amplitude up to 100%, so per-level intensity is indistinguishable:
  // callers read this to warn that LIGHT/MEDIUM/STRONG/HIGH feel identical, and toWaveform() gates the
  // fall ramp on it (a ramp would be lost when every non-zero amplitude rounds up to full).
  override val hasAmplitudeControl: Boolean by lazy {
    vibrator.hasAmplitudeControl()
  }

  @RequiresPermission(Manifest.permission.VIBRATE)
  override suspend fun execute(pattern: HapticPattern) {
    currentCoroutineContext().ensureActive()
    executeAsync(pattern).awaitCompletion()
  }

  @RequiresPermission(Manifest.permission.VIBRATE)
  override fun executeAsync(pattern: HapticPattern): PlaybackSessions.Session = sessions.start {
    if (pattern.events.none { it.durationMs > 0L && it.intensity.value > 0f }) {
      return@start NativePlayback(pattern.rawSpanMs())
    }
    if (!isSupported) return@start null
    val waveform = vibratePattern(pattern)
    if (waveform == null) {
      NativePlayback(pattern.rawSpanMs())
    } else {
      NativePlayback(waveform.playbackDurationMs()) { cancelIfLastPlayed(waveform) }
    }
  }

  @RequiresPermission(Manifest.permission.VIBRATE)
  override fun release() = sessions.release { }

  /** Plays [pattern] and returns the played waveform, or null when there is nothing to vibrate. */
  @RequiresPermission(Manifest.permission.VIBRATE)
  private fun vibratePattern(pattern: HapticPattern): Waveform? {
    val waveform = pattern.toWaveform() ?: return null
    val vibrationEffect = VibrationEffect.createWaveform(waveform.timings, waveform.amplitudes, -1)
    synchronized(vibratorLock) {
      stopLastPlayed()
      vibrator.vibrateWithUsage(vibrationEffect, usage)
      lastPlayed = waveform
      lastVibrator = vibrator
    }
    return waveform
  }

  @RequiresPermission(Manifest.permission.VIBRATE)
  private fun cancelIfLastPlayed(waveform: Waveform) = synchronized(vibratorLock) {
    if (lastPlayed === waveform) {
      lastPlayed = null
      lastVibrator = null
      vibrator.cancel()
    }
  }

  /**
   * Translates a [HapticPattern] (events on a timeline) into the two parallel arrays Android's
   * [VibrationEffect.createWaveform] expects: `timings` (how long each slice lasts) and `amplitudes`
   * (how hard the motor buzzes during it, 0 = off). Android plays one amplitude at a time, so the
   * pattern's overlapping, intensity-bearing events must first be flattened into a single serial
   * track of non-overlapping slices.
   *
   * Worked example — `Haptic(100ms, STRONG) + Delay(50ms) + Haptic(100ms, MEDIUM)` on an LRA:
   * ```
   * events        STRONG |##########|      MEDIUM |##########|     two overlapping/spaced events
   *                       0        100  150       250            with intensities, on a timeline
   *
   * 1. mergeToSerial   -> [100 @0.75][50 @gap][100 @0.5]         one serial track, gaps explicit;
   *                                                              overlaps would resolve to the
   *                                                              louder event (max, not sum)
   *
   * 2. insertFallRamps -> [100 @0.75][8 @0.38][42 @gap][100 @0.5]  the 50ms gap lends its first 8ms
   *                                  \_ramp_/                       to a fade-down step, so a hard
   *                                                                 drop to 0 doesn't ring (LRA only)
   *
   * 3. quantize        timings  = [100,  8, 42, 100]             intensity 0..1 -> amplitude 0..255;
   *                    amplitudes=[191, 95,  0, 127]             zero stays 0; positive intensity
   *                                                              floors to 1 (never silent-by-rounding)
   *
   * 4. applyDeviceCompat timings  = [100, 8, 42, 100, 1]         trailing 1ms-off terminates the
   *                      amplitudes=[191,95,  0, 127, 0]         waveform cleanly; a single-event
   *                                                              pattern also gets a Samsung primer
   * ```
   *
   * Returns null (so the caller plays nothing) when [mergeToSerial] yields no active slice — i.e.
   * an empty, zero-duration, or all-zero pattern. Without this guard step 4 would still append the
   * compat segments, making the motor buzz for a pattern the user meant to be silent.
   *
   * Fall ramps (step 2) only soften `active -> gap` transitions where a real gap follows, not the
   * pattern's final active slice: that trailing drop to 0 is handled by the compat 1ms-off segment
   * (step 4), which lets the driver's active braking settle the actuator rather than a ramp.
   */
  internal fun HapticPattern.toWaveform(): Waveform? {
    // 1. Flatten overlapping events into one serial timeline of [HapticSegment]s.
    val serial = mergeToSerial(events)
    if (serial.none { it.intensity > 0f }) return null

    // 2. Soften active->gap amplitude drops, but only where the motor can render the in-between
    //    levels (LRA); on ERM every non-zero amplitude rounds up to full, so a ramp is pointless.
    val segments = if (hasAmplitudeControl) insertFallRamps(serial) else serial

    // 3. Quantize each segment into a (timing, amplitude) pair.
    val timings = mutableListOf<Long>()
    val amplitudes = mutableListOf<Int>()
    for (segment in segments) {
      timings += segment.durationMs
      amplitudes += segment.toAmplitude()
    }

    // 4. Append the device-compat segments (Samsung primer + clean trailing termination).
    return applyDeviceCompat(timings, amplitudes, isSingleEvent = events.size == 1)
  }

  /**
   * Post-processes the quantized waveform with device-compat segments:
   * single-event patterns get a 1ms off + 1ms on primer (Samsung), and every pattern gets a
   * trailing 1ms gap so the waveform terminates cleanly.
   *
   * The primer exists so devices that drop a single-segment [VibrationEffect.createWaveform]
   * (they need an off-segment to recognize it as a real pattern) still fire — it is a recognition
   * aid, not a motor warm-up, so it is appended after the active slice rather than prepended. A
   * leading pair would add a perceptible pre-buzz; the 1ms tail here is imperceptible.
   */
  private fun applyDeviceCompat(
    timings: MutableList<Long>,
    amplitudes: MutableList<Int>,
    isSingleEvent: Boolean,
  ): Waveform {
    if (isSingleEvent) {
      timings += 1L
      amplitudes += 0
      timings += 1L
      amplitudes += 1
    }

    timings += 1L
    amplitudes += 0

    return Waveform(timings.toLongArray(), amplitudes.toIntArray())
  }

  private fun HapticSegment.toAmplitude(): Int = if (intensity == 0f) 0 else (intensity * MAX_AMPLITUDE).toInt().coerceIn(1, MAX_AMPLITUDE)

  // The played waveform's length is the sum of its slice timings (compat segments included). Signature
  // is asymmetric with iOS's playbackDurationMs() on purpose: playback length is derived from a
  // different input per platform (Android = the waveform actually played, iOS = the pattern).
  private fun Waveform.playbackDurationMs(): Long = timings.sum()

  internal data class Waveform(
    val timings: LongArray,
    val amplitudes: IntArray,
  ) {
    override fun equals(other: Any?): Boolean {
      if (this === other) return true
      if (other !is Waveform) return false
      return timings.contentEquals(other.timings) && amplitudes.contentEquals(other.amplitudes)
    }

    override fun hashCode(): Int {
      var result = timings.contentHashCode()
      result = 31 * result + amplitudes.contentHashCode()
      return result
    }
  }

  companion object {
    private const val MAX_AMPLITUDE = 255

    // Executors share the app's vibrator, so an older one must not cancel a newer one's waveform.
    private val vibratorLock = Any()
    private var lastPlayed: Waveform? = null
    private var lastVibrator: Vibrator? = null

    // Android can silently reject a vibration while an alarm, a ringtone, or a repeating vibration plays.
    // Stop another executor's first, which only the Vibrator that started it can do.
    private fun stopLastPlayed() {
      if (lastPlayed != null) lastVibrator?.cancel()
      lastPlayed = null
      lastVibrator = null
    }
  }
}

/**
 * Creates an Android-specific [HapticExecutor].
 *
 * @param context Must be an instance of `android.content.Context`
 * @return AndroidHapticExecutor implementation
 * @throws IllegalArgumentException if context is null or not a Context
 */
@RequiresApi(Build.VERSION_CODES.O)
actual fun createHapticExecutor(context: Any?): HapticExecutor = DefaultAndroidHapticExecutor(requireAndroidContext(context))

/** Creates an Android-specific [HapticExecutor] that plays every haptic for [androidUsage]. */
@RequiresApi(Build.VERSION_CODES.O)
actual fun createHapticExecutor(context: Any?, androidUsage: AndroidHapticUsage): HapticExecutor = DefaultAndroidHapticExecutor(requireAndroidContext(context), usage = androidUsage)

private fun requireAndroidContext(context: Any?): Context {
  requireNotNull(context) { "Context is required for Android HapticExecutor" }
  require(context is Context) { "Context must be android.content.Context" }
  return context
}
