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
 * The native path selected for a complete pattern.
 *
 * Later releases can add values, so give a `when` an `else` branch.
 */
public enum class HapticPlaybackBackend {
  SILENT,
  UNSUPPORTED,
  CUSTOM,
  ANDROID_ENVELOPE,
  ANDROID_PRIMITIVES,
  ANDROID_WAVEFORM,
  IOS_CORE_HAPTICS,
}

/** Device capabilities with the same meaning across platforms. Native effect support stays in each executor. */
public data class HapticDeviceCapabilities(
  val supportsHaptics: Boolean,
  val supportsAmplitudeControl: Boolean,
)

/**
 * Describes a planned playback without starting the motor.
 *
 * [logicalDurationMs] is the authored timeline; [estimatedNativeDurationMs] includes any native
 * pulse or compatibility tail. For an endless pattern both cover one pass. Neither duration is a measurement of physical actuator completion.
 * [approximations] lists how the output differs from the authored pattern. Native startup errors
 * are thrown by execution, rather than reported as successful playback here.
 */
public data class HapticPlaybackDiagnostics(
  val backend: HapticPlaybackBackend,
  val capabilities: HapticDeviceCapabilities,
  val logicalDurationMs: Long,
  val estimatedNativeDurationMs: Long,
  val approximations: List<HapticApproximation> = emptyList(),
  val unsupportedReason: String? = null,
)
