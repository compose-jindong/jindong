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
package io.github.compose.jindong

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Composition
import androidx.compose.runtime.CompositionLocalContext
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import io.github.compose.jindong.compose.JindongApplier
import io.github.compose.jindong.core.element.SequenceElement
import io.github.compose.jindong.core.element.toHapticPattern
import io.github.compose.jindong.core.model.HapticPattern
import io.github.compose.jindong.executor.LocalHapticExecutor
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.cancellation.CancellationException

/**
 * Composable that compiles the haptic pattern in [content] and plays it when [keys] change.
 *
 * Entering composition does not play. A change to any key recompiles and plays the pattern,
 * cancelling the previous playback. The reactive behavior follows three rules.
 *
 * 1. Values read inside [content] are frozen at compile time. The pattern is compiled once per key
 *    change through a single-shot composition that never recomposes (see [compilePattern]), so a
 *    state value the block captures is read once and does not update on its own. The same applies to
 *    a CompositionLocal of the surrounding composition.
 * 2. Keys are the playback trigger. Put a value in [keys] exactly when its change should fire
 *    playback. A slider value passed as a key fires on every drag step; state that only shapes the
 *    pattern belongs inside [content] as a parameter.
 * 3. Cancel-and-restart is best effort. A key change cancels the in-flight playback before starting
 *    the new one, ordered by the manager's state lock. The platform stop calls do not report
 *    completion, so a few milliseconds of physical overlap are possible.
 *
 * To make a value both shape the pattern and re-fire when it changes, pass it as a key and read it
 * inside the block:
 *
 * ```
 * var count by remember { mutableStateOf(0) }
 *
 * Jindong(count) {
 *     Haptic(100.ms)
 *     Haptic(50.ms, intensity = HapticIntensity.STRONG)
 * }
 *
 * Button(onClick = { count++ }) {
 *     Text("Trigger Haptic")
 * }
 * ```
 *
 * To embed a prebuilt pattern and re-fire when it changes, thread it through the keys and place it
 * with [io.github.compose.jindong.dsl.Clip]:
 *
 * ```
 * Jindong(pattern) { Clip(pattern) }
 * ```
 *
 * To also play on entry, use `playOnInitialComposition = true`. Without it, constant or absent keys
 * never play, and a call with no keys does not compile. Keys detect value changes, not truth: both
 * `false` to `true` and `true` to `false` trigger playback.
 *
 * @param keys Keys that trigger playback when changed
 * @param content DSL block defining the haptic pattern
 */
@Composable
fun Jindong(
  vararg keys: Any?,
  content: @Composable JindongScope.() -> Unit,
) = Jindong(*keys, playOnInitialComposition = false, content = content)

/**
 * Compiles [content] and plays it when [keys] change, with an explicit initial playback policy.
 *
 * When [playOnInitialComposition] is false, only the initial playback of this composition entry is
 * skipped. Later key changes recompile the current content and play once. Leaving and re-entering
 * composition resets this policy. Changing only the option does not trigger playback.
 *
 * @param keys Keys that trigger recompilation and playback when changed
 * @param playOnInitialComposition Whether to play on first entry into composition
 * @param content DSL block defining the haptic pattern, frozen until the next key change
 */
@Composable
fun Jindong(
  vararg keys: Any?,
  playOnInitialComposition: Boolean,
  content: @Composable JindongScope.() -> Unit,
) {
  val entry = remember { JindongEntry() }
  val shouldPlay = entry.hasCommitted || playOnInitialComposition
  val pattern = rememberHapticPattern(*keys, content = content)
  val executor = LocalHapticExecutor.current

  // Advance at commit so a key change before the first effect runs still plays.
  SideEffect { entry.hasCommitted = true }

  LaunchedEffect(*keys) {
    if (shouldPlay) {
      try {
        executor.execute(pattern)
      } catch (cancellation: CancellationException) {
        throw cancellation
      } catch (_: Exception) {
        // Missing feedback must not crash the UI. HapticHandle.failure reports the cause.
      }
    }
  }
}

/** Catches a call without keys, which has nothing to trigger playback. */
@Deprecated(
  message = "Without keys nothing triggers playback, so this never plays. Pass a key that changes, " +
    "or set playOnInitialComposition = true to play on entry.",
  replaceWith = ReplaceWith("Jindong(Unit, playOnInitialComposition = true, content = content)"),
  level = DeprecationLevel.ERROR,
)
@Composable
fun Jindong(content: @Composable JindongScope.() -> Unit) = Jindong(Unit, content = content)

private class JindongEntry {
  var hasCommitted = false
}

/**
 * Internal class that manages the Composition for haptic pattern compilation.
 */
private class JindongCompositionHost : AutoCloseable {
  private val rootElement = SequenceElement()
  private val applier = JindongApplier(rootElement)
  private val recomposer = Recomposer(EmptyCoroutineContext)
  private val composition = Composition(applier, recomposer)

  override fun close() {
    dispose()
  }

  fun setContent(locals: CompositionLocalContext?, content: @Composable JindongScope.() -> Unit) {
    // setContent applies the initial tree synchronously; compilation must never recompose it.
    composition.setContent {
      val scope = JindongScopeImpl()
      if (locals == null) scope.content() else CompositionLocalProvider(locals) { scope.content() }
    }
  }

  fun buildPattern(): HapticPattern = rootElement.toHapticPattern()

  fun dispose() {
    composition.dispose()
    recomposer.cancel()
  }
}

/**
 * Compiles a haptic DSL block into a [HapticPattern].
 *
 * This function creates an internal Composition to build the node tree,
 * collects events from the tree, and disposes the Composition.
 *
 * @param locals CompositionLocals that [content] can read, or null for their defaults
 * @param content The DSL block defining the haptic pattern
 * @return The compiled [HapticPattern] containing scheduled events
 */
internal fun compilePattern(
  locals: CompositionLocalContext? = null,
  content: @Composable JindongScope.() -> Unit,
): HapticPattern = JindongCompositionHost()
  .use { host ->
    host.setContent(locals, content)
    host.buildPattern()
  }
