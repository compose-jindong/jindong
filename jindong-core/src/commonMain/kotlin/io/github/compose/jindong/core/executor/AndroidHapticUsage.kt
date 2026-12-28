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
 * What a haptic is for on Android, the only platform where this has an effect.
 *
 * Android uses it to decide which vibration setting applies and whether the haptic can play while the
 * app is in the background.
 *
 * The default is [Touch].
 *
 * The exact rules can differ between Android versions and vendors. Android 12 and earlier have no
 * media category for vibration, so they can treat a short [Media] haptic as touch feedback.
 *
 * iOS has no matching setting for custom haptics.
 */
public enum class AndroidHapticUsage {
  /** Feedback for a user action. Follows the touch feedback setting. */
  Touch,

  /** Haptics that accompany media or a game. Follows the media vibration setting where one exists. */
  Media,

  /** An alarm. Can play from the background. */
  Alarm,

  /** A notification. Can play from the background. */
  Notification,

  /** An incoming call. Can play from the background. */
  Ringtone,
}
