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

/**
 * One way the native output differs from the authored pattern.
 *
 * Check [kind] in code. [description] is an English explanation for logs and debug screens, and its
 * wording can change in any release.
 */
public data class HapticApproximation(
  val kind: HapticApproximationKind,
  val description: String,
)

/**
 * The kind of a [HapticApproximation].
 *
 * A kind describes the selected native path. It can be reported for a pattern that does not depend on
 * what was lost. Several approximations of one pattern can share a kind.
 *
 * Later releases can add values, so give a `when` an `else` branch.
 */
public enum class HapticApproximationKind {
  /** Every audible intensity plays at full strength, because the motor only turns on and off. */
  AmplitudeLost,

  /** Sharpness is ignored. */
  SharpnessLost,

  /** Sharpness selects one of a few fixed textures. */
  SharpnessQuantized,

  /** An intensity curve plays as short constant steps. */
  CurveSampled,

  /** The platform path decides the length or shape of a transient's pulse. */
  TransientShaped,

  /** Overlapping events play as one output that follows the strongest event. */
  OverlapMerged,

  /** Output starts or changes slightly off its authored time. */
  TimingShifted,

  /** Vibration continues past its authored end. Silent padding does not count. */
  DurationExtended,

  /** Continuous output can have a short break or restart. */
  OutputInterrupted,

  /** A more expressive native path was not usable for this pattern on this device. */
  BackendFallback,
}

internal fun MutableList<HapticApproximation>.report(kind: HapticApproximationKind, description: String) {
  add(HapticApproximation(kind, description))
}
