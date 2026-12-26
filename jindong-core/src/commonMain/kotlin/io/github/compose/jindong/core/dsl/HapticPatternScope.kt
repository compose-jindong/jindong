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
@file:Suppress("DEPRECATION")

package io.github.compose.jindong.core.dsl

import io.github.compose.jindong.core.InternalJindongApi
import io.github.compose.jindong.core.element.DelayElement
import io.github.compose.jindong.core.element.HapticElement
import io.github.compose.jindong.core.element.ParallelElement
import io.github.compose.jindong.core.element.PatternElement
import io.github.compose.jindong.core.element.RepeatElement
import io.github.compose.jindong.core.element.RepeatForeverElement
import io.github.compose.jindong.core.element.SequenceElement
import io.github.compose.jindong.core.element.VibrationElement
import io.github.compose.jindong.core.element.isEndless
import io.github.compose.jindong.core.element.toHapticPattern
import io.github.compose.jindong.core.model.HapticCurve
import io.github.compose.jindong.core.model.HapticEventType
import io.github.compose.jindong.core.model.HapticIntensity
import io.github.compose.jindong.core.model.HapticPattern
import io.github.compose.jindong.core.model.IosHapticParameters
import io.github.compose.jindong.core.model.MAX_PATTERN_EVENTS
import io.github.compose.jindong.core.model.ScheduledHapticEvent
import io.github.compose.jindong.core.toHapticMilliseconds
import kotlin.time.Duration

/**
 * DSL scope for building haptic patterns.
 *
 * This scope provides functions to define haptic events, delays, sequences,
 * and repetitions in a declarative manner.
 *
 * ## Example
 * ```kotlin
 * val pattern = buildHapticPattern {
 *     haptic(100.ms)
 *     delay(50.ms)
 *     repeat(3) {
 *         haptic(25.ms, HapticIntensity.STRONG)
 *     }
 * }
 * ```
 *
 * @see buildHapticPattern
 */
@HapticDslMarker
class HapticPatternScope internal constructor() {

  internal val rootElement: SequenceElement = SequenceElement()

  /**
   * Adds a haptic vibration event.
   *
   * @param duration Duration of the vibration
   * @param intensity Vibration intensity (default: [HapticIntensity.MEDIUM])
   * @param iosParameters Legacy sharpness holder; prefer [continuous] with `sharpness`
   */
  fun haptic(
    duration: Duration,
    intensity: HapticIntensity = HapticIntensity.MEDIUM,
    iosParameters: IosHapticParameters? = null,
  ) {
    rootElement.children.add(
      VibrationElement(
        durationMs = duration.toHapticMilliseconds(),
        intensity = intensity,
        iosParameters = iosParameters,
      ),
    )
  }

  /** Adds an instantaneous impact. Its physical pulse length is chosen by the backend. */
  fun transient(
    intensity: HapticIntensity = HapticIntensity.MEDIUM,
    sharpness: Float = 0.5f,
  ) {
    include(
      HapticPattern(
        listOf(
          ScheduledHapticEvent(
            startTimeMs = 0L,
            durationMs = 0L,
            intensity = intensity,
            eventType = HapticEventType.TRANSIENT,
            sharpness = sharpness,
          ),
        ),
      ),
    )
  }

  /** Adds positive-duration feedback. A supplied curve replaces its corresponding fixed value. */
  fun continuous(
    duration: Duration,
    intensity: HapticIntensity = HapticIntensity.MEDIUM,
    sharpness: Float = 0.5f,
    intensityCurve: HapticCurve? = null,
    sharpnessCurve: HapticCurve? = null,
  ) {
    include(
      HapticPattern(
        listOf(
          ScheduledHapticEvent(
            startTimeMs = 0L,
            durationMs = duration.toHapticMilliseconds(),
            intensity = intensity,
            eventType = HapticEventType.CONTINUOUS,
            sharpness = sharpness,
            intensityCurve = intensityCurve,
            sharpnessCurve = sharpnessCurve,
          ),
        ),
      ),
    )
  }

  /**
   * Adds a delay (silent pause) between haptic events.
   *
   * @param duration Duration of the delay
   */
  fun delay(duration: Duration) {
    rootElement.children.add(
      DelayElement(durationMs = duration.toHapticMilliseconds()),
    )
  }

  /**
   * Repeats the given block [count] times.
   *
   * Example:
   * ```kotlin
   * repeat(3) {
   *     haptic(50.ms)
   *     delay(25.ms)
   * }
   * ```
   *
   * @param count Number of repetitions
   * @param block Block to repeat
   */
  fun repeat(count: Int, block: HapticPatternScope.() -> Unit) {
    val repeatElement = RepeatElement(count)
    val innerScope = HapticPatternScope()
    innerScope.block()
    repeatElement.children.addAll(innerScope.rootElement.children)
    rootElement.children.add(repeatElement)
  }

  /**
   * Repeats the given block [count] times with access to the current iteration index.
   *
   * This is useful for creating patterns that change with each iteration,
   * such as fading effects.
   *
   * Example:
   * ```kotlin
   * repeatWithIndex(5) { index ->
   *     val intensity = HapticIntensity.Custom(1.0f - (index * 0.2f))
   *     haptic(50.ms, intensity)
   *     delay(25.ms)
   * }
   * ```
   *
   * @param count Number of eagerly expanded iterations, from 0 through 10,000
   * @param block Block to repeat with iteration index (0-based)
   */
  fun repeatWithIndex(count: Int, block: HapticPatternScope.(index: Int) -> Unit) {
    validateIndexedRepeatCount(count)
    val firstChild = rootElement.children.size
    for (i in 0 until count) {
      block(i)
    }
    // Iterations expand in place, so the finished tree no longer shows that this content was nested.
    require(rootElement.children.drop(firstChild).none { it.isEndless }) {
      "repeatForever or an endless clip must be the last item at the top level of a pattern, not inside repeatWithIndex"
    }
  }

  /**
   * Repeats the given block until playback is stopped.
   *
   * It must be the last item at the top level of the pattern, and the block must have a duration above
   * zero. Content before it plays once as an intro. The platform repeats the block, so laps do not drift
   * with coroutine timing.
   *
   * Example:
   * ```kotlin
   * val ringing = buildHapticPattern {
   *     repeatForever {
   *         haptic(400.ms)
   *         delay(600.ms)
   *     }
   * }
   * val handle = ringing.playAsync()
   * handle.cancel()
   * ```
   *
   * @param block Block that forms one lap
   */
  fun repeatForever(block: HapticPatternScope.() -> Unit) {
    val innerScope = HapticPatternScope()
    innerScope.block()
    val element = RepeatForeverElement()
    element.children.addAll(innerScope.rootElement.children)
    rootElement.children.add(element)
  }

  /**
   * Groups child elements into a sequence.
   *
   * This is mainly useful for organizing complex patterns, as elements
   * are already sequential by default.
   *
   * Example:
   * ```kotlin
   * sequence {
   *     haptic(100.ms)
   *     delay(50.ms)
   * }
   * ```
   *
   * @param block Block containing sequenced elements
   */
  fun sequence(block: HapticPatternScope.() -> Unit) {
    val sequenceElement = SequenceElement()
    val innerScope = HapticPatternScope()
    innerScope.block()
    sequenceElement.children.addAll(innerScope.rootElement.children)
    rootElement.children.add(sequenceElement)
  }

  /**
   * Starts every direct child at the same time, lasting as long as the longest child.
   * Use [sequence] inside a branch to place its delay and events consecutively.
   */
  fun parallel(block: HapticPatternScope.() -> Unit) {
    val innerScope = HapticPatternScope()
    innerScope.block()
    val parallelElement = ParallelElement()
    parallelElement.children.addAll(innerScope.rootElement.children)
    rootElement.children.add(parallelElement)
  }

  /**
   * Includes an existing [HapticPattern] at the current position.
   *
   * This enables pattern composition and reuse. An endless pattern is allowed only as the last item
   * at the top level.
   *
   * Example:
   * ```kotlin
   * val clickPattern = buildHapticPattern {
   *     haptic(50.ms, HapticIntensity.MEDIUM)
   * }
   *
   * val composedPattern = buildHapticPattern {
   *     include(clickPattern)
   *     delay(100.ms)
   *     include(clickPattern)
   * }
   * ```
   *
   * @param pattern The pattern to include
   */
  fun include(pattern: HapticPattern) {
    rootElement.children.add(PatternElement(pattern))
  }

  /**
   * Places a prebuilt [pattern] on the timeline at the current position.
   *
   * Alias for [include] that shares the vocabulary of the Compose `Clip` node, so a pattern reads the
   * same whether it is assembled with the builder DSL or the Compose DSL.
   *
   * Example:
   * ```kotlin
   * val composedPattern = buildHapticPattern {
   *     clip(clickPattern)
   *     delay(100.ms)
   *     clip(clickPattern)
   * }
   * ```
   *
   * @param pattern The pattern to place on the timeline
   */
  fun clip(pattern: HapticPattern) = include(pattern)

  internal fun build(): HapticPattern = rootElement.toHapticPattern()
}

/**
 * Builds a [HapticPattern] using the haptic DSL.
 *
 * This is the main entry point for creating haptic patterns without Compose.
 *
 * ## Example
 * ```kotlin
 * val pattern = buildHapticPattern {
 *     haptic(100.ms)
 *     delay(50.ms)
 *     repeat(2) {
 *         haptic(30.ms, HapticIntensity.STRONG)
 *     }
 * }
 *
 * // Execute the pattern
 * lifecycleScope.launch {
 *     pattern.play()
 * }
 * ```
 *
 * @param block The DSL block for defining the pattern
 * @return The constructed [HapticPattern]
 * @see HapticPatternScope
 */
fun buildHapticPattern(block: HapticPatternScope.() -> Unit): HapticPattern {
  val scope = HapticPatternScope()
  scope.block()
  return scope.build()
}

/** Checks the eager indexed-iteration resource bound shared by the core and Compose DSLs. */
@InternalJindongApi
public fun validateIndexedRepeatCount(count: Int) {
  require(count in 0..MAX_PATTERN_EVENTS) {
    "indexed repeat count must be in 0..$MAX_PATTERN_EVENTS, was $count"
  }
}
