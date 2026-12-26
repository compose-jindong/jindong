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
package io.github.compose.jindong.core.dsl

import io.github.compose.jindong.core.model.HapticIntensity
import io.github.compose.jindong.core.model.HapticPattern
import io.github.compose.jindong.core.ms
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain

class RepeatForeverTest :
  FunSpec({
    val ringing = buildHapticPattern {
      repeatForever {
        haptic(400.ms)
        delay(600.ms)
      }
    }

    fun rejected(block: HapticPatternScope.() -> Unit): String = shouldThrow<IllegalArgumentException> { buildHapticPattern(block) }.message!!

    test("the loop covers the block including trailing silence") {
      ringing.isEndless shouldBe true
      ringing.loopStartMs shouldBe 0L
      ringing.durationMs shouldBe 1000L
      ringing.events.map { it.startTimeMs } shouldBe listOf(0L)
    }

    test("content before the loop is an intro outside the lap") {
      val pattern = buildHapticPattern {
        transient()
        delay(50.ms)
        repeat(2) { haptic(20.ms) }
        repeatForever {
          repeat(2) {
            haptic(10.ms)
            delay(5.ms)
          }
        }
      }
      pattern.loopStartMs shouldBe 90L
      pattern.durationMs shouldBe 120L
      pattern.events.map { it.startTimeMs } shouldBe listOf(0L, 50L, 70L, 90L, 105L)
    }

    test("an endless clip keeps its intro and loop at the last position") {
      val withIntro = buildHapticPattern {
        haptic(30.ms)
        repeatForever { haptic(20.ms) }
      }
      val pattern = buildHapticPattern {
        delay(100.ms)
        clip(withIntro)
      }
      pattern.loopStartMs shouldBe 130L
      pattern.durationMs shouldBe 150L
    }

    test("content after endless content is rejected") {
      rejected {
        repeatForever { haptic(10.ms) }
        delay(10.ms)
      } shouldContain "nothing can come after it"
      rejected {
        clip(ringing)
        clip(ringing)
      } shouldContain "nothing can come after it"
    }

    test("nesting names the container") {
      val nested = mapOf<String, HapticPatternScope.() -> Unit>(
        "inside Repeat" to { repeat(0) { repeatForever { haptic(10.ms) } } },
        "inside repeatWithIndex" to { repeatWithIndex(1) { repeatForever { haptic(10.ms) } } },
        "inside Parallel" to { parallel { repeatForever { haptic(10.ms) } } },
        "inside Sequence" to { sequence { repeatForever { haptic(10.ms) } } },
        "inside another RepeatForever" to { repeatForever { repeatForever { haptic(10.ms) } } },
        "not inside Repeat" to { repeatForever { repeat(2) { clip(ringing) } } },
        "not inside repeatWithIndex" to { repeatWithIndex(1) { clip(ringing) } },
      )
      nested.forEach { (message, block) -> rejected(block) shouldContain message }
    }

    test("a lap needs a duration above zero") {
      rejected { repeatForever { } } shouldContain "duration above zero"
      rejected { repeatForever { transient() } } shouldContain "duration above zero"
      rejected { repeatForever { delay(0.ms) } } shouldContain "duration above zero"
    }

    test("an intro transient cannot land on the loop start") {
      rejected {
        transient()
        repeatForever { haptic(10.ms) }
      } shouldContain "Add a delay of at least 1 ms"
      buildHapticPattern {
        transient()
        delay(1.ms)
        repeatForever {
          delay(10.ms)
          transient()
        }
      }.loopStartMs shouldBe 1L
    }

    test("a finite pattern stays finite") {
      buildHapticPattern { haptic(10.ms, HapticIntensity.STRONG) }.isEndless shouldBe false
      HapticPattern.Empty.isEndless shouldBe false
    }
  })
