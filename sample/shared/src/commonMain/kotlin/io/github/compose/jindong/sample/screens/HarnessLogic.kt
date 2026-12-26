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
package io.github.compose.jindong.sample.screens

import io.github.compose.jindong.core.dsl.buildHapticPattern
import io.github.compose.jindong.core.model.HapticIntensity
import io.github.compose.jindong.core.model.HapticPattern
import io.github.compose.jindong.core.model.repeated
import io.github.compose.jindong.core.model.reversed
import io.github.compose.jindong.core.model.scaleIntensity
import io.github.compose.jindong.core.model.timeStretch
import io.github.compose.jindong.core.ms
import kotlin.math.ceil

/** The named strengths of the library, and one that the user sets. */
internal enum class Strength(val intensity: HapticIntensity?) {
  Light(HapticIntensity.LIGHT),
  Medium(HapticIntensity.MEDIUM),
  Strong(HapticIntensity.STRONG),
  High(HapticIntensity.HIGH),
  Custom(null),
}

internal val presetStrengths: List<Strength> = Strength.entries - Strength.Custom

internal fun singlePattern(durationMs: Int, intensity: Float, startMs: Int = 0): HapticPattern = buildHapticPattern {
  if (startMs > 0) delay(startMs.ms)
  haptic(durationMs.ms, HapticIntensity.Custom(intensity))
}

/** Four rising strengths of 100 ms each. */
internal fun staircasePattern(): HapticPattern = buildHapticPattern {
  presetStrengths.forEachIndexed { index, strength ->
    delay(if (index == 0) 20.ms else 80.ms)
    haptic(100.ms, checkNotNull(strength.intensity))
  }
}

/** Ramp direction for Repeat-with-Index. */
internal enum class RampDirection(val label: String) {
  In("Fade in"),
  Out("Fade out"),
  None("Constant"),
}

/**
 * Per-cycle intensity ramp for iteration [i] of [count] passes.
 *
 * `f = (count <= 1) ? 0 : i / (count - 1)`
 * - [RampDirection.In]:  `0.2 + 0.8f` (weak to strong)
 * - [RampDirection.Out]: `1.0 - 0.8f` (strong to weak)
 * - [RampDirection.None]: flat `0.7`
 */
internal fun ramp(
  i: Int,
  count: Int,
  dir: RampDirection,
): Float {
  val f = if (count <= 1) 0f else i.toFloat() / (count - 1)
  return when (dir) {
    RampDirection.In -> 0.2f + 0.8f * f
    RampDirection.Out -> 1.0f - 0.8f * f
    RampDirection.None -> 0.7f
  }
}

/**
 * Timeline window for the Timing screen: `max(600, ceil(total / 200) * 200)` where
 * [totalMs] is the sum of all node durations, floored at 200.
 */
internal fun timingWindow(totalMs: Int): Long {
  val total = maxOf(200, totalMs)
  val rounded = ceil(total / 200.0).toLong() * 200L
  return maxOf(600L, rounded)
}

/** A node in the Timing screen rhythm builder: either a tap of [ms] or a pause of [ms]. */
internal enum class NodeType { Tap, Pause }

internal data class Node(
  val type: NodeType,
  val ms: Int,
)

internal const val TAP_INTENSITY = 0.7f

internal val defaultRhythm: List<Node> = listOf(Node(NodeType.Tap, 30), Node(NodeType.Pause, 120), Node(NodeType.Tap, 30))

/** One vibration for each tap. A pause only moves the time forward. */
internal fun timingPattern(nodes: List<Node>): HapticPattern = buildHapticPattern {
  nodes.forEach { node ->
    when (node.type) {
      NodeType.Tap -> haptic(node.ms.ms, HapticIntensity.Custom(TAP_INTENSITY))
      NodeType.Pause -> delay(node.ms.ms)
    }
  }
}

internal const val UNIT_INTENSITY = 0.7f

internal fun repeatPattern(count: Int): HapticPattern = buildHapticPattern {
  repeat(count) {
    haptic(60.ms, HapticIntensity.Custom(UNIT_INTENSITY))
    delay(90.ms)
  }
}

internal val ringingPattern: HapticPattern = buildHapticPattern {
  haptic(100.ms, HapticIntensity.STRONG)
  delay(200.ms)
  repeatForever {
    haptic(400.ms)
    delay(600.ms)
  }
}

internal fun repeatIndexPattern(count: Int, direction: RampDirection): HapticPattern = buildHapticPattern {
  repeat(count) { index ->
    haptic(70.ms, HapticIntensity.Custom(ramp(index, count, direction)))
    delay(70.ms)
  }
}

internal fun reactiveCountPattern(count: Int): HapticPattern = buildHapticPattern {
  repeat(count) {
    haptic(60.ms, HapticIntensity.Custom(0.7f))
    delay(80.ms)
  }
}

/** About what the default spring plays: strong pulses at the crossings, then a light one at rest. */
internal val springPreviewPattern: HapticPattern = buildHapticPattern {
  repeat(3) {
    haptic(24.ms, HapticIntensity.STRONG)
    delay(200.ms)
  }
  delay(120.ms)
  haptic(24.ms, HapticIntensity.LIGHT)
}

/** Timeline window of a preset, with a little room after the end. */
internal fun presetWindow(durationMs: Long): Long = maxOf((durationMs * 1.1).toLong(), 200L)

/**
 * The fixed base pattern for the Algebra screen: an asymmetric strong→weak ramp with
 * widening gaps. Front-loaded and lopsided so that [reversed] visibly flips it and [timeStretch] /
 * [scaleIntensity] read at a glance on the timeline.
 */
internal fun algebraBasePattern(): HapticPattern = buildHapticPattern {
  haptic(70.ms, HapticIntensity.Custom(0.9f))
  delay(80.ms)
  haptic(50.ms, HapticIntensity.Custom(0.6f))
  delay(150.ms)
  haptic(40.ms, HapticIntensity.Custom(0.3f))
}

/** A single algebra transform the demo can toggle on top of the base pattern. */
internal enum class AlgebraTransform(
  val label: String,
  val expression: String,
) {
  None("Unchanged", "base"),
  Scale("scaleIntensity", "base.scaleIntensity(0.5)"),
  Stretch("timeStretch", "base.timeStretch(2.0)"),
  Reverse("reversed", "base.reversed()"),
  Repeat("repeated", "base.repeated(3)"),
}

/** Applies [transform] to [base], returning the transformed pattern the second timeline renders. */
internal fun AlgebraTransform.apply(base: HapticPattern): HapticPattern = when (this) {
  AlgebraTransform.None -> base
  AlgebraTransform.Scale -> base.scaleIntensity(SCALE_FACTOR)
  AlgebraTransform.Stretch -> base.timeStretch(STRETCH_FACTOR)
  AlgebraTransform.Reverse -> base.reversed()
  AlgebraTransform.Repeat -> base.repeated(REPEAT_TIMES)
}

internal const val SCALE_FACTOR = 0.5f
internal const val STRETCH_FACTOR = 2.0f
internal const val REPEAT_TIMES = 3

/**
 * Timeline window shared by both Algebra timelines so base and result share one time axis and the
 * transform reads as a change against a fixed scale: `max(600, ceil(maxSpan / 100) * 100)`, where
 * [maxSpanMs] is the larger of the base and transformed spans.
 */
internal fun algebraWindow(maxSpanMs: Long): Long {
  val rounded = ceil(maxOf(1L, maxSpanMs) / 100.0).toLong() * 100L
  return maxOf(600L, rounded)
}
