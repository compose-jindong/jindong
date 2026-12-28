package io.github.compose.jindong.docs

import io.github.compose.jindong.core.dsl.HapticPatternScope
import io.github.compose.jindong.core.dsl.buildHapticPattern
import io.github.compose.jindong.core.model.HapticIntensity
import io.github.compose.jindong.core.model.HapticPattern
import io.github.compose.jindong.core.model.IosHapticParameters
import io.github.compose.jindong.core.model.repeated
import io.github.compose.jindong.core.model.reversed
import io.github.compose.jindong.core.model.scaleIntensity
import io.github.compose.jindong.core.model.then
import io.github.compose.jindong.core.model.timeStretch
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

internal class CodeError(val kind: String, val at: Int, val detail: String) : Exception(detail)

/** Longer patterns say nothing more on a page, and a huge repeat count would freeze the tab. */
private const val MAX_CALLS = 500

/** The most steps for one text: tokens, also when a loop reads them again, and haptics that a transform copies. */
private const val MAX_WORK = 20_000

/** Deeper code would overflow the stack of the browser. */
private const val MAX_DEPTH = 50

/**
 * Reads the small part of Kotlin that haptic patterns use and calls the DSL of the library with it.
 *
 * Every number, default, and range check comes from the library. This class only turns text into calls.
 */
internal class Interpreter(source: String) {
  private val tokens = tokenize(source)
  private var index = 0
  private var calls = 0L
  private var work = 0L
  private var depth = 0

  /** How often the repeats around the current statement play it. */
  private var plays = 1L

  fun run(): HapticPattern {
    val names = mutableMapOf<String, Any>()
    var result: HapticPattern? = null
    skipSeparators()
    while (peek().type != Type.END) {
      result = topLevel(names) ?: result
      endOfStatement()
    }
    return result ?: fail("empty", peek())
  }

  /** `val name = ...`, `Jindong(keys) { ... }`, or an expression with a pattern in it. */
  private fun topLevel(names: MutableMap<String, Any>): HapticPattern? {
    if (accept("val")) {
      val name = expect(Type.NAME)
      expectText("=")
      val value = expression(names)
      names[name.text] = value
      return value as? HapticPattern
    }
    if (peek().text == "Jindong") {
      next()
      if (peek().text == "(") skipParentheses()
      return pattern(names)
    }
    val start = peek()
    return expression(names) as? HapticPattern ?: fail("unknown", start)
  }

  /** The keys decide when a pattern plays. They do not change the pattern. */
  private fun skipParentheses() {
    val open = next()
    var depth = 1
    while (depth > 0) {
      val token = next()
      when (token.text) {
        "(" -> depth++
        ")" -> depth--
        "" -> fail("unclosed", open)
      }
    }
  }

  private fun pattern(names: Map<String, Any>): HapticPattern {
    val start = peek()
    return playing(1) { guarded(start) { buildHapticPattern { block(names) } } }
  }

  private fun HapticPatternScope.block(names: Map<String, Any>, parameter: ((String) -> Map<String, Any>)? = null) = nested {
    val open = peek()
    expectText("{")
    work(names.size, open)
    skipSeparators()
    var scope = names
    if (peek().type == Type.NAME && peek(1).text == "->") {
      val name = next()
      next()
      scope = parameter?.invoke(name.text) ?: fail("unknown", name)
    } else if (parameter != null) {
      scope = parameter("it")
    }
    skipSeparators()
    val locals = scope.toMutableMap()
    while (peek().text != "}") {
      if (peek().type == Type.END) fail("unclosed", open)
      statement(locals)
      if (peek().text != "}") endOfStatement()
    }
    next()
  }

  private fun HapticPatternScope.statement(names: MutableMap<String, Any>) {
    if (accept("val")) {
      val name = expect(Type.NAME)
      expectText("=")
      names[name.text] = expression(names)
      return
    }
    val name = expect(Type.NAME)
    // Code in `Repeat(0)` never plays, but it still takes time to read.
    count(maxOf(plays, 1L), name)
    when (name.text) {
      "Haptic", "haptic" -> {
        val arguments = arguments(names, "duration", "intensity")
        val duration = arguments.duration("duration", name)
        val intensity = arguments.optional<HapticIntensity>("intensity", "intensity") ?: HapticIntensity.MEDIUM
        // Sharpness has no picture here. It carries the place in the source through repeats and transforms.
        guarded(name) { haptic(duration, intensity, IosHapticParameters(sharpness = name.at.toFloat())) }
      }

      "Delay", "delay" -> {
        val duration = arguments(names, "duration").duration("duration", name)
        guarded(name) { delay(duration) }
      }

      "Repeat", "repeat" -> {
        val count = arguments(names, "count", "times").int("count", name)
        checkSize(plays * count, name)
        guarded(name) { repeat(count) { playing(plays * count) { block(names) } } }
      }

      "RepeatWithIndex", "repeatWithIndex" -> {
        val count = arguments(names, "count").int("count", name)
        checkSize(count.toLong(), name)
        val body = index
        if (count == 0) buildHapticPattern { block(names) { names + (it to 0.0) } }
        guarded(name) {
          repeatWithIndex(count) { i ->
            this@Interpreter.index = body
            block(names) { names + (it to i.toDouble()) }
          }
        }
      }

      "Sequence", "sequence" -> {
        if (peek().text == "(") arguments(names)
        guarded(name) { sequence { block(names) } }
      }

      "Clip", "clip", "include" -> {
        val pattern = arguments(names, "pattern").required<HapticPattern>("pattern", "pattern", name)
        count(plays * pattern.events.size, name)
        guarded(name) { clipPattern(pattern) }
      }

      else -> fail("unknown", name)
    }
  }

  private fun HapticPatternScope.clipPattern(pattern: HapticPattern) = include(pattern)

  private fun checkSize(size: Long, at: Token) {
    if (size > MAX_CALLS) fail("tooLong", at)
  }

  private fun work(steps: Int, at: Token) {
    work += steps
    if (work > MAX_WORK) fail("tooLong", at)
  }

  private fun count(added: Long, at: Token) {
    calls += added
    checkSize(calls, at)
  }

  private inline fun <T> playing(times: Long, action: () -> T): T {
    val outer = plays
    plays = times
    return action().also { plays = outer }
  }

  private inline fun <T> nested(action: () -> T): T {
    if (++depth > MAX_DEPTH) fail("tooLong", peek())
    return action().also { depth-- }
  }

  private fun join(first: HapticPattern, second: HapticPattern, at: Token): HapticPattern {
    work(first.events.size + second.events.size, at)
    checkSize(first.events.size.toLong() + second.events.size, at)
    return first then second
  }

  // --- Expressions ---

  private fun expression(names: Map<String, Any>): Any = nested { sum(names) }

  private fun sum(names: Map<String, Any>): Any {
    var left = term(names)
    while (true) {
      val operator = peek()
      when {
        operator.text == "+" || operator.text == "-" -> {
          next()
          left = calculate(left, operator, term(names))
        }

        operator.text == "then" -> {
          next()
          val right = term(names)
          left = join(left as? HapticPattern ?: fail("type", operator), right as? HapticPattern ?: fail("type", operator), operator)
        }

        else -> return left
      }
    }
  }

  private fun term(names: Map<String, Any>): Any {
    var left = unary(names)
    while (peek().text == "*" || peek().text == "/") {
      val operator = next()
      left = calculate(left, operator, unary(names))
    }
    return left
  }

  private fun unary(names: Map<String, Any>): Any {
    if (peek().text != "-") return postfix(names)
    val operator = next()
    return when (val value = nested { unary(names) }) {
      is Double -> -value
      is Duration -> -value
      else -> fail("type", operator)
    }
  }

  private fun calculate(left: Any, operator: Token, right: Any): Any = guarded(operator) { calculated(left, operator, right) }

  private fun calculated(left: Any, operator: Token, right: Any): Any = when {
    left is Double && right is Double -> when (operator.text) {
      "+" -> left + right
      "-" -> left - right
      "*" -> left * right
      else -> left / right
    }

    left is Duration && right is Duration && operator.text == "+" -> left + right
    left is Duration && right is Duration && operator.text == "-" -> left - right
    left is Duration && right is Double && operator.text == "*" -> left * right
    left is Double && right is Duration && operator.text == "*" -> right * left
    left is Duration && right is Double && operator.text == "/" -> left / right
    left is HapticPattern && right is HapticPattern && operator.text == "+" -> join(left, right, operator)
    else -> fail("type", operator)
  }

  private fun postfix(names: Map<String, Any>): Any {
    var value = primary(names)
    while (true) {
      // A call chain can go on in the next line.
      var ahead = 0
      while (peek(ahead).type == Type.LINE) ahead++
      if (peek(ahead).text != ".") return value
      index += ahead + 1
      val member = expect(Type.NAME)
      value = when {
        value is Double && member.text == "ms" -> guarded(member) { value.milliseconds }
        value is Double && member.text == "milliseconds" -> guarded(member) { value.milliseconds }
        value is Double && member.text == "seconds" -> guarded(member) { value.seconds }
        value is Double && member.text in conversions -> call(names).let { value }
        value is HapticPattern -> transform(value, member, names)
        else -> fail("unknown", member)
      }
    }
  }

  private fun call(names: Map<String, Any>) = arguments(names)

  private fun transform(pattern: HapticPattern, name: Token, names: Map<String, Any>): HapticPattern {
    work(pattern.events.size, name)
    return transformed(pattern, name, names)
  }

  private fun transformed(pattern: HapticPattern, name: Token, names: Map<String, Any>): HapticPattern = when (name.text) {
    "scaleIntensity" -> {
      val factor = arguments(names, "factor").number("factor", name)
      guarded(name) { pattern.scaleIntensity(factor.toFloat()) }
    }

    "timeStretch" -> {
      val factor = arguments(names, "factor").number("factor", name)
      guarded(name) { pattern.timeStretch(factor.toFloat()) }
    }

    "repeated" -> {
      val times = arguments(names, "times").int("times", name)
      checkSize(times.toLong(), name)
      checkSize(times.toLong() * pattern.events.size, name)
      work(times.coerceAtLeast(0) * pattern.events.size, name)
      guarded(name) { pattern.repeated(times) }
    }

    "reversed" -> {
      arguments(names)
      pattern.reversed()
    }

    "then" -> join(pattern, arguments(names, "other").required("other", "pattern", name), name)

    else -> fail("unknown", name)
  }

  private fun primary(names: Map<String, Any>): Any {
    val token = next()
    return when {
      token.type == Type.NUMBER -> token.text.trimEnd('f', 'F', 'L').replace("_", "").toDoubleOrNull() ?: fail("unknown", token)

      token.text == "(" -> expression(names).also { expectText(")") }

      token.text == "HapticIntensity" -> {
        expectText(".")
        intensity(expect(Type.NAME), names)
      }

      token.text == "buildHapticPattern" -> pattern(names)

      token.type == Type.NAME -> names[token.text] ?: fail("unknown", token)

      else -> fail("unexpected", token)
    }
  }

  private fun intensity(name: Token, names: Map<String, Any>): HapticIntensity = when (name.text) {
    "LIGHT" -> HapticIntensity.LIGHT
    "MEDIUM" -> HapticIntensity.MEDIUM
    "STRONG" -> HapticIntensity.STRONG
    "HIGH" -> HapticIntensity.HIGH
    "Custom" -> HapticIntensity.Custom(arguments(names, "customValue").number("customValue", name).toFloat())
    else -> fail("unknown", name)
  }

  // --- Arguments ---

  private inner class Arguments(val values: Map<String, Pair<Token, Any>>) {
    inline fun <reified T : Any> optional(name: String, kind: String): T? {
      val (token, value) = values[name] ?: return null
      return value as? T ?: throw CodeError("expected.$kind", token.at, token.text)
    }

    inline fun <reified T : Any> required(name: String, kind: String, at: Token): T =
      optional<T>(name, kind) ?: throw CodeError("expected.$kind", at.at, at.text)

    fun number(name: String, at: Token): Double = required(name, "number", at)

    fun int(name: String, at: Token): Int {
      val number = number(name, at)
      if (number != number.toInt().toDouble()) throw CodeError("expected.number", at.at, at.text)
      return number.toInt()
    }

    fun duration(name: String, at: Token): Duration = required(name, "duration", at)
  }

  private fun arguments(names: Map<String, Any>, vararg parameters: String): Arguments {
    val open = peek()
    expectText("(")
    val values = mutableMapOf<String, Pair<Token, Any>>()
    skipLines()
    while (peek().text != ")") {
      if (peek().type == Type.END) fail("unclosed", open)
      val start = peek()
      val name = if (start.type == Type.NAME && peek(1).text == "=") {
        index += 2
        start.text
      } else {
        parameters.getOrNull(values.size)
      }
      if (name == null || name !in parameters) fail("unknown", start)
      skipLines()
      values[name] = start to expression(names)
      skipLines()
      if (peek().text == ",") next() else if (peek().text != ")") fail(if (peek().type == Type.END) "unclosed" else "unexpected", if (peek().type == Type.END) open else peek())
      skipLines()
    }
    next()
    return Arguments(values)
  }

  // --- Tokens ---

  private fun peek(ahead: Int = 0): Token = tokens[minOf(index + ahead, tokens.lastIndex)]

  private fun next(): Token = peek().also {
    work(1, it)
    if (index < tokens.lastIndex) index++
  }

  private fun accept(text: String): Boolean = (peek().text == text).also { if (it) next() }

  private fun expect(type: Type): Token = next().also { if (it.type != type) fail("unexpected", it) }

  private fun expectText(text: String) {
    val token = peek()
    if (token.text != text) throw CodeError("missing", token.at, text)
    next()
  }

  private fun skipLines() {
    while (peek().type == Type.LINE) next()
  }

  private fun skipSeparators() {
    while (peek().type == Type.LINE || peek().text == ";") next()
  }

  private fun endOfStatement() {
    val token = peek()
    if (token.type != Type.LINE && token.text != ";" && token.type != Type.END) fail("unexpected", token)
    skipSeparators()
  }

  private fun fail(kind: String, token: Token): Nothing = throw CodeError(if (token.type == Type.END && kind == "unexpected") "end" else kind, token.at, token.text)

  /** Shows the message of the library when it rejects a value. */
  private inline fun <T> guarded(at: Token, action: () -> T): T = try {
    action()
  } catch (error: IllegalArgumentException) {
    throw CodeError("library", at.at, error.message.orEmpty())
  }

  private companion object {
    val conversions = setOf("toFloat", "toInt", "toLong", "toDouble")
  }
}

private enum class Type { NAME, NUMBER, SYMBOL, LINE, END }

private class Token(val type: Type, val text: String, val at: Int)

private val pieces = Regex("""//[^\n]*|/\*[\s\S]*?\*/|[ \t\r]+|(\n)|(\d[\d_]*(?:\.\d+)?[fFL]?)|([\p{L}_][\p{L}\p{N}_]*)|(->|[(){}.,;=+\-*/])""")

private fun tokenize(source: String): List<Token> = buildList {
  var at = 0
  while (at < source.length) {
    val match = pieces.matchAt(source, at) ?: throw CodeError("unexpected", at, source[at].toString())
    val (line, number, name, symbol) = match.destructured
    when {
      line.isNotEmpty() -> add(Token(Type.LINE, "", at))
      number.isNotEmpty() -> add(Token(Type.NUMBER, number, at))
      name.isNotEmpty() -> add(Token(Type.NAME, name, at))
      symbol.isNotEmpty() -> add(Token(Type.SYMBOL, symbol, at))
    }
    at = match.range.last + 1
  }
  add(Token(Type.END, "", source.length))
}
