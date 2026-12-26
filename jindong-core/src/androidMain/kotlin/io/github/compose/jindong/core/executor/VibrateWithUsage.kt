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
import android.media.AudioAttributes
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.annotation.RequiresApi
import androidx.annotation.RequiresPermission

/** Plays [effect] for [usage]. Without a usage, Android classifies the effect itself. */
@RequiresApi(Build.VERSION_CODES.O)
@RequiresPermission(Manifest.permission.VIBRATE)
internal fun Vibrator.vibrateWithUsage(effect: VibrationEffect, usage: HapticUsage?) {
  if (usage == null) {
    vibrate(effect)
    return
  }
  if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
    val vibrationUsage = when (usage) {
      HapticUsage.Touch -> VibrationAttributes.USAGE_TOUCH
      HapticUsage.Media -> VibrationAttributes.USAGE_MEDIA
      HapticUsage.Alarm -> VibrationAttributes.USAGE_ALARM
      HapticUsage.Notification -> VibrationAttributes.USAGE_NOTIFICATION
      HapticUsage.Ringtone -> VibrationAttributes.USAGE_RINGTONE
    }
    vibrate(effect, VibrationAttributes.createForUsage(vibrationUsage))
  } else {
    val audioUsage = when (usage) {
      HapticUsage.Touch -> AudioAttributes.USAGE_ASSISTANCE_SONIFICATION
      HapticUsage.Media -> AudioAttributes.USAGE_MEDIA
      HapticUsage.Alarm -> AudioAttributes.USAGE_ALARM
      HapticUsage.Notification -> AudioAttributes.USAGE_NOTIFICATION
      HapticUsage.Ringtone -> AudioAttributes.USAGE_NOTIFICATION_RINGTONE
    }
    @Suppress("DEPRECATION")
    vibrate(effect, AudioAttributes.Builder().setUsage(audioUsage).build())
  }
}
