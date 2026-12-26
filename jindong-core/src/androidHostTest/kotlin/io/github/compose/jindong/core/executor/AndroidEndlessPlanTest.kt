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

import io.github.compose.jindong.core.dsl.HapticPatternScope
import io.github.compose.jindong.core.dsl.buildHapticPattern
import io.github.compose.jindong.core.model.HapticControlPoint
import io.github.compose.jindong.core.model.HapticCurve
import io.github.compose.jindong.core.model.HapticIntensity
import io.github.compose.jindong.core.model.HapticPattern
import io.github.compose.jindong.core.ms
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe

private const val COMPARED_LAPS = 5

class AndroidEndlessPlanTest :
  FunSpec({
    test("a lap has exactly its authored length with no compatibility segments") {
      val plan = plan(
        endless(lap = {
          haptic(400.ms, HapticIntensity.STRONG)
          delay(600.ms)
        }),
      )
      plan.diagnostics.backend shouldBe HapticPlaybackBackend.ANDROID_WAVEFORM
      plan.waveform!!.repeatIndex shouldBe 0
      plan.waveform.durationMs shouldBe 1000L
      plan.diagnostics.estimatedNativeDurationMs shouldBe 1000L
    }

    test("the repeat index is the segment boundary at the loop start even when amplitudes match") {
      val waveform = plan(endless(intro = { haptic(100.ms) }, lap = { haptic(300.ms) })).waveform!!
      waveform.timings shouldBe longArrayOf(100, 300)
      waveform.repeatIndex shouldBe 1
    }

    test("envelopes and primitives are never selected and diagnostics say so") {
      val pattern = endless(lap = {
        transient()
        delay(500.ms)
      })
      val capable = capabilities(36).copy(
        supportsEnvelopeEffects = true,
        envelopeLimits = AndroidEnvelopeLimits(16, 20L, 1000L, 16_000L),
        primitiveDurationsMs = AndroidPrimitive.entries.associateWith { 10 },
      )
      planAndroidPlayback(pattern.copy(loopStartMs = null), capable).diagnostics.backend shouldNotBe HapticPlaybackBackend.ANDROID_WAVEFORM
      val plan = planAndroidPlayback(pattern, capable)
      plan.diagnostics.backend shouldBe HapticPlaybackBackend.ANDROID_WAVEFORM
      plan.diagnostics.approximations shouldContain "Endless playback always uses a repeating waveform, not envelope or primitive effects."
    }

    test("every lap matches the same timeline written out") {
      val rise = HapticCurve(listOf(HapticControlPoint(0L, 0f), HapticControlPoint(50L, 1f)))
      val laps = listOf<HapticPatternScope.() -> Unit>(
        {
          haptic(40.ms)
          delay(60.ms)
        },
        // The fall ramp crosses into the next lap.
        {
          delay(50.ms)
          haptic(40.ms, HapticIntensity.STRONG)
        },
        {
          delay(50.ms)
          haptic(40.ms, HapticIntensity.STRONG)
          delay(3.ms)
        },
        // The pulse crosses into the next lap, from its last millisecond and from its very end.
        {
          delay(99.ms)
          transient()
          delay(1.ms)
        },
        {
          delay(100.ms)
          transient()
        },
        {
          transient()
          delay(6.ms)
        },
        {
          continuous(50.ms, intensityCurve = rise)
          delay(20.ms)
        },
      )
      val intros = listOf<HapticPatternScope.() -> Unit>(
        { },
        { haptic(30.ms) },
        {
          transient()
          delay(2.ms)
        },
      )
      for (api in listOf(29, 36)) {
        for (amplitude in listOf(true, false)) {
          for (intro in intros) {
            for (lap in laps) {
              val pattern = endless(intro, lap)
              val lapMs = pattern.durationMs - pattern.loopStartMs!!
              val written = buildHapticPattern {
                intro()
                repeat(COMPARED_LAPS + 1) { lap() }
              }
              val length = (pattern.loopStartMs!! + COMPARED_LAPS * lapMs).toInt()
              val actual = plan(pattern, api, amplitude).waveform!!.played(length)
              actual shouldBe plan(written, api, amplitude).waveform!!.played(length)
            }
          }
        }
      }
    }

    test("before API 29 a run that enters a loop without silence turns off once") {
      val pattern = endless(intro = { haptic(100.ms) }, lap = { haptic(300.ms) })
      measuredByOldService(plan(pattern, 29).waveform!!) shouldBe false
      for (api in 26..28) {
        val fixed = plan(pattern, api).waveform!!
        fixed.timings shouldBe longArrayOf(99, 1, 300)
        fixed.amplitudes[1] shouldBe 0
        fixed.repeatIndex shouldBe 2
        measuredByOldService(fixed) shouldBe true
      }
      val oneMillisecondIntro = plan(endless(intro = { haptic(1.ms) }, lap = { haptic(300.ms) }), 26).waveform!!
      oneMillisecondIntro.timings shouldBe longArrayOf(1, 300)
      oneMillisecondIntro.amplitudes[0] shouldBe 0
      plan(endless(lap = { haptic(300.ms) }), 26).waveform!!.timings shouldBe longArrayOf(300)
    }

    test("a loop with too many segments is unsupported") {
      val plan = plan(
        endless(lap = {
          repeat(300) {
            haptic(10.ms)
            delay(10.ms)
          }
        }),
      )
      plan.diagnostics.backend shouldBe HapticPlaybackBackend.UNSUPPORTED
    }

    test("a silent loop has no waveform") {
      plan(endless(lap = { delay(100.ms) })).diagnostics.backend shouldBe HapticPlaybackBackend.SILENT
    }
  })

private fun endless(intro: HapticPatternScope.() -> Unit = { }, lap: HapticPatternScope.() -> Unit): HapticPattern = buildHapticPattern {
  intro()
  repeatForever(lap)
}

private fun capabilities(api: Int, amplitude: Boolean = true) = AndroidPlaybackCapabilities(api, HapticDeviceCapabilities(true, amplitude))

private fun plan(pattern: HapticPattern, api: Int = 36, amplitude: Boolean = true) = planAndroidPlayback(pattern, capabilities(api, amplitude))

/** Amplitude for each of the first [lengthMs] milliseconds, following the repeat index. */
private fun AndroidWaveform.played(lengthMs: Int): List<Int> = buildList {
  var index = 0
  while (size < lengthMs) {
    if (index == timings.size) {
      if (repeatIndex < 0) break
      index = repeatIndex
    }
    repeat(timings[index].toInt()) { add(amplitudes[index]) }
    index++
  }
}.let { played -> (played + List(maxOf(0, lengthMs - played.size)) { 0 }).take(lengthMs) }

/** Whether the ON-run scan of the API 26 to 28 vibrator service ends from every segment it can start at. */
private fun measuredByOldService(waveform: AndroidWaveform): Boolean = waveform.timings.indices.all { start ->
  var index = start
  repeat(waveform.timings.size * 3) {
    if (waveform.amplitudes[index] == 0) return@all true
    index++
    if (index == waveform.timings.size) index = waveform.repeatIndex
    if (index == start) return@all true
  }
  false
}
