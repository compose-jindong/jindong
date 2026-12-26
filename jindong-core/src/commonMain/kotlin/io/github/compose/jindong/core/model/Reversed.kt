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

/** Reflects events across [HapticPattern.durationMs], exchanging leading and trailing silence. Rejects an endless pattern. */
public fun HapticPattern.reversed(): HapticPattern {
  requireFinite(this, "reversed")
  return copy(
    events = events.map { event ->
      fun reverse(curve: HapticCurve?): HapticCurve? = curve?.let {
        HapticCurve(it.points.asReversed().map { point -> point.copy(timeMs = event.durationMs - point.timeMs) })
      }
      event.copy(
        startTimeMs = durationMs - checkedTimeAdd(event.startTimeMs, event.durationMs, "reversed event"),
        eventType = event.eventType,
        intensityCurve = reverse(event.intensityCurve),
        sharpnessCurve = reverse(event.sharpnessCurve),
      )
    },
  )
}
