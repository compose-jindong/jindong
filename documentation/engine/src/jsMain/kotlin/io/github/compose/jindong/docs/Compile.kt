package io.github.compose.jindong.docs

import io.github.compose.jindong.core.executor.insertFallRamps
import io.github.compose.jindong.core.executor.mergeToSerial

/**
 * One haptic on the timeline, as the library schedules it. Times are in milliseconds.
 *
 * @property at the position of its `Haptic` call in the source
 */
@JsExport
class Pulse(val start: Double, val duration: Double, val intensity: Double, val at: Int)

/**
 * @property pulses the events of the compiled `HapticPattern`
 * @property android the steps the Android executor makes from them: overlaps merged, drops softened
 */
@JsExport
class Compiled(
  val pulses: Array<Pulse>,
  val android: Array<Pulse>,
  val problem: Problem?,
)

/** @property at the position in the source */
@JsExport
class Problem(val kind: String, val at: Int, val detail: String)

@JsExport
fun compile(source: String): Compiled = try {
  val events = Interpreter(source).run().events
  Compiled(
    pulses = events.map { Pulse(it.startTimeMs.toDouble(), it.durationMs.toDouble(), it.intensity.value.toDouble(), it.iosParameters?.sharpness?.toInt() ?: -1) }.toTypedArray(),
    android = insertFallRamps(mergeToSerial(events))
      .map { Pulse(it.startTimeMs.toDouble(), it.durationMs.toDouble(), it.intensity.toDouble(), -1) }.toTypedArray(),
    problem = null,
  )
} catch (error: CodeError) {
  failed(error.kind, error.at, error.detail)
} catch (error: Throwable) {
  // The code can come from a link, so nothing that it causes may reach the page as an exception.
  failed("library", 0, error.message.orEmpty())
}

private fun failed(kind: String, at: Int, detail: String) = Compiled(emptyArray(), emptyArray(), Problem(kind, at, detail))
