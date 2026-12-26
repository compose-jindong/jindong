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
package io.github.compose.jindong.core.model

import io.github.compose.jindong.core.dsl.buildHapticPattern
import io.github.compose.jindong.core.ms
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.string.shouldContain

class EndlessPatternTest :
  FunSpec({
    val endless = buildHapticPattern {
      haptic(100.ms)
      repeatForever {
        haptic(40.ms)
        delay(60.ms)
      }
    }
    val finite = buildHapticPattern { haptic(50.ms) }

    test("the constructor rejects a loop start outside the timeline or inside an event") {
      val events = listOf(ScheduledHapticEvent(0L, 100L, HapticIntensity.STRONG))
      for (start in listOf(-1L, 100L, 50L)) {
        shouldThrow<IllegalArgumentException> { HapticPattern(events, 100L, start) }
      }
      HapticPattern(events, 101L, 100L).isEndless shouldBe true
    }

    test("equality and copy include the loop start") {
      val once = endless.copy(loopStartMs = null)
      once.isEndless shouldBe false
      once shouldNotBe endless
      once.copy(loopStartMs = 100L) shouldBe endless
      once.copy(loopStartMs = 100L).hashCode() shouldBe endless.hashCode()
      endless.copy() shouldBe endless
    }

    test("transforms that need an end reject an endless pattern") {
      val operations = mapOf<String, () -> HapticPattern>(
        "then" to { endless then finite },
        "then " to { endless + finite },
        "reversed" to { endless.reversed() },
        "repeated" to { endless.repeated(0) },
      )
      operations.forEach { (name, operation) ->
        val message = shouldThrow<IllegalArgumentException> { operation() }.message!!
        message shouldContain name.trim()
        message shouldContain "repeats forever"
      }
    }

    test("a finite pattern before an endless one joins its intro") {
      val pattern = finite then endless
      pattern.loopStartMs shouldBe 150L
      pattern.durationMs shouldBe 250L
      val transient = buildHapticPattern { transient() }
      val loopOnly = buildHapticPattern { repeatForever { haptic(10.ms) } }
      shouldThrow<IllegalArgumentException> { transient then loopOnly }
      (transient then endless).loopStartMs shouldBe 100L
    }

    test("scaleIntensity and timeStretch keep the loop") {
      endless.scaleIntensity(0.5f).loopStartMs shouldBe 100L
      val stretched = endless.timeStretch(1.5f)
      stretched.loopStartMs shouldBe 150L
      stretched.durationMs shouldBe 300L
    }

    test("timeStretch rejects rounding that would empty the loop or replay the intro") {
      val shortLoop = HapticPattern(emptyList(), 101L, 100L)
      shouldThrow<IllegalArgumentException> { shortLoop.timeStretch(0.4f) }.message!! shouldContain "loop rounds to 0ms"
      val closeIntro = buildHapticPattern {
        transient()
        delay(1.ms)
        repeatForever { delay(100.ms) }
      }
      shouldThrow<IllegalArgumentException> { closeIntro.timeStretch(0.4f) }.message!! shouldContain "start of the endless loop"
    }
  })
