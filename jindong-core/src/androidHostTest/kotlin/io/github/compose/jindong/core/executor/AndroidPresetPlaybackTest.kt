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

import io.github.compose.jindong.core.HapticPresets
import io.github.compose.jindong.core.allPresets
import io.kotest.assertions.withClue
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

private fun waveformOnly(amplitude: Boolean) = AndroidPlaybackCapabilities(
  apiLevel = 26,
  device = HapticDeviceCapabilities(true, amplitude),
)

private val primitiveCapable = AndroidPlaybackCapabilities(
  apiLevel = 31,
  device = HapticDeviceCapabilities(true, true),
  primitiveDurationsMs = mapOf(AndroidPrimitive.CLICK to 12, AndroidPrimitive.TICK to 5, AndroidPrimitive.LOW_TICK to 12),
)

private val envelopeCapable = primitiveCapable.copy(
  apiLevel = 36,
  supportsEnvelopeEffects = true,
  envelopeLimits = AndroidEnvelopeLimits(16, 20L, 1000L, 16_000L),
)

/** Lengths of alternating ON and OFF runs, without the compatibility tail that follows the last pulse. */
private fun AndroidWaveform.rhythm(): List<Long> {
  val runs = mutableListOf<Pair<Boolean, Long>>()
  timings.zip(amplitudes.toList()).forEach { (duration, amplitude) ->
    val on = amplitude > 0
    if (runs.lastOrNull()?.first == on) runs[runs.lastIndex] = on to runs.last().second + duration else runs += on to duration
  }
  return runs.dropLastWhile { (on, duration) -> !on || duration == 1L }.map { it.second }
}

class AndroidPresetPlaybackTest :
  FunSpec({
    fun backends(capabilities: AndroidPlaybackCapabilities) = allPresets.mapValues { planAndroidPlayback(it.value, capabilities).diagnostics.backend }

    test("every preset plays as a waveform with and without amplitude control") {
      listOf(true, false).forEach { amplitude ->
        backends(waveformOnly(amplitude)).values.toSet() shouldBe setOf(HapticPlaybackBackend.ANDROID_WAVEFORM)
      }
    }

    test("tap presets play as primitives and the others keep playing as waveforms") {
      backends(primitiveCapable) shouldBe mapOf(
        "Success" to HapticPlaybackBackend.ANDROID_PRIMITIVES,
        "Warning" to HapticPlaybackBackend.ANDROID_WAVEFORM,
        "Error" to HapticPlaybackBackend.ANDROID_PRIMITIVES,
        "Selection" to HapticPlaybackBackend.ANDROID_PRIMITIVES,
        "LightImpact" to HapticPlaybackBackend.ANDROID_WAVEFORM,
        "HeavyImpact" to HapticPlaybackBackend.ANDROID_WAVEFORM,
      )
      planAndroidPlayback(HapticPresets.Success, primitiveCapable).primitives.size shouldBe 2
      planAndroidPlayback(HapticPresets.Error, primitiveCapable).primitives.size shouldBe 4
    }

    test("an envelope device plays Warning as an envelope and the others on their usual path") {
      backends(envelopeCapable) shouldBe backends(primitiveCapable) + ("Warning" to HapticPlaybackBackend.ANDROID_ENVELOPE)
    }

    test("rhythm alone distinguishes the presets without amplitude control") {
      val rhythms = allPresets.mapValues { planAndroidPlayback(it.value, waveformOnly(amplitude = false)).waveform!!.rhythm() }
      rhythms shouldBe mapOf(
        "Success" to listOf(10L, 90L, 10L),
        "Warning" to listOf(100L, 100L, 100L),
        "Error" to listOf(10L, 60L, 10L, 60L, 10L, 60L, 10L),
        "Selection" to listOf(10L),
        "LightImpact" to listOf(25L),
        "HeavyImpact" to listOf(60L),
      )
      val entries = rhythms.entries.toList()
      entries.forEachIndexed { index, (name, rhythm) ->
        entries.drop(index + 1).forEach { (otherName, other) ->
          withClue("$name and $otherName") {
            val (shorter, longer) = listOf(rhythm.first(), other.first()).sorted()
            (rhythm.size != other.size || longer >= shorter * 2) shouldBe true
          }
        }
      }
    }
  })
