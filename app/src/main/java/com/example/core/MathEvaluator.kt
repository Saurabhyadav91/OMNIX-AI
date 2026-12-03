package com.example.core

import java.text.DecimalFormat
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

object MathEvaluator {

    fun evaluate(expression: String): Result<Double> {
        val cleaned = preprocessNaturalMath(expression)
        if (cleaned.isBlank()) {
            return Result.failure(IllegalArgumentException("Empty expression"))
        }
        return try {
            val parser = Parser(cleaned)
            val value = parser.parseExpression()
            if (!parser.isAtEnd()) {
                Result.failure(IllegalArgumentException("Unexpected character at position ${parser.pos}"))
            } else if (value.isNaN() || value.isInfinite()) {
                Result.failure(ArithmeticException("Undefined mathematical result"))
            } else {
                Result.success(value)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun formatResult(value: Double): String {
        val rounded = kotlin.math.round(value)
        return if (abs(value - rounded) < 1e-9 && abs(rounded) < 1e15) {
            rounded.toLong().toString()
        } else {
            DecimalFormat("#,##0.######").format(value)
        }
    }

    fun tryEvaluateNaturalPrompt(prompt: String): Pair<String, Double>? {
        val lower = prompt.trim().lowercase()
        val percentMatch = Regex("""(\d+(?:\.\d+)?)\s*%\s*(?:of|का)\s*(\d+(?:\.\d+)?)""").find(lower)
        if (percentMatch != null) {
            val pct = percentMatch.groupValues[1].toDoubleOrNull() ?: return null
            val base = percentMatch.groupValues[2].toDoubleOrNull() ?: return null
            val res = (pct / 100.0) * base
            return "${formatResult(pct)}% of ${formatResult(base)}" to res
        }

        val stripped = lower
            .removePrefix("calculate ")
            .removePrefix("compute ")
            .removePrefix("what is ")
            .removePrefix("solve ")
            .removePrefix("हिसाब ")
            .removeSuffix("?")
            .replace("×", "*")
            .replace("÷", "/")
            .trim()

        val hasOperatorOrFunc = stripped.any { it in "+-*/^%" } ||
            listOf("sqrt(", "sin(", "cos(", "tan(", "log(", "ln(").any { stripped.contains(it) }
        if (!hasOperatorOrFunc || !stripped.any { it.isDigit() }) {
            return null
        }

        val allowedOnly = stripped.all {
            it.isDigit() || it.isWhitespace() || it in "+-*/^%()." || it in 'a'..'z'
        }
        if (!allowedOnly) return null

        val evaluated = evaluate(stripped).getOrNull() ?: return null
        return stripped to evaluated
    }

    private fun preprocessNaturalMath(raw: String): String {
        return raw
            .replace("×", "*")
            .replace("÷", "/")
            .replace("−", "-")
            .replace(",", "")
            .trim()
    }

    private class Parser(private val input: String) {
        var pos: Int = 0

        fun isAtEnd(): Boolean {
            skipWhitespace()
            return pos >= input.length
        }

        private fun skipWhitespace() {
            while (pos < input.length && input[pos].isWhitespace()) {
                pos++
            }
        }

        private fun currentChar(): Char? = if (pos < input.length) input[pos] else null

        private fun eat(ch: Char): Boolean {
            skipWhitespace()
            if (currentChar() == ch) {
                pos++
                return true
            }
            return false
        }

        fun parseExpression(): Double {
            var x = parseTerm()
            while (true) {
                x = when {
                    eat('+') -> x + parseTerm()
                    eat('-') -> x - parseTerm()
                    else -> return x
                }
            }
        }

        private fun parseTerm(): Double {
            var x = parseFactor()
            while (true) {
                x = when {
                    eat('*') -> x * parseFactor()
                    eat('/') -> {
                        val divisor = parseFactor()
                        if (divisor == 0.0) throw ArithmeticException("Division by zero")
                        x / divisor
                    }
                    eat('%') -> {
                        val mod = parseFactor()
                        if (mod == 0.0) throw ArithmeticException("Modulo by zero")
                        x % mod
                    }
                    else -> return x
                }
            }
        }

        private fun parseFactor(): Double {
            if (eat('+')) return parseFactor()
            if (eat('-')) return -parseFactor()

            var x: Double
            val startPos = pos
            skipWhitespace()
            when {
                eat('(') -> {
                    x = parseExpression()
                    if (!eat(')')) throw IllegalArgumentException("Missing closing ')'")
                }
                currentChar()?.let { it.isDigit() || it == '.' } == true -> {
                    val numStart = pos
                    while (pos < input.length && (input[pos].isDigit() || input[pos] == '.')) {
                        pos++
                    }
                    x = input.substring(numStart, pos).toDouble()
                }
                currentChar()?.isLetter() == true -> {
                    val nameStart = pos
                    while (pos < input.length && input[pos].isLetter()) {
                        pos++
                    }
                    val func = input.substring(nameStart, pos).lowercase()
                    x = when (func) {
                        "pi" -> Math.PI
                        "e" -> Math.E
                        else -> {
                            val arg = if (eat('(')) {
                                val inner = parseExpression()
                                if (!eat(')')) throw IllegalArgumentException("Missing ')' after $func")
                                inner
                            } else {
                                parseFactor()
                            }
                            when (func) {
                                "sqrt" -> {
                                    if (arg < 0) throw ArithmeticException("Negative sqrt")
                                    sqrt(arg)
                                }
                                "sin" -> sin(Math.toRadians(arg))
                                "cos" -> cos(Math.toRadians(arg))
                                "tan" -> tan(Math.toRadians(arg))
                                "log" -> log10(arg)
                                "ln" -> ln(arg)
                                "abs" -> abs(arg)
                                else -> throw IllegalArgumentException("Unknown function: $func (at $startPos)")
                            }
                        }
                    }
                }
                else -> throw IllegalArgumentException("Unexpected character: '${currentChar()}'")
            }

            if (eat('^')) {
                x = x.pow(parseFactor())
            }
            return x
        }
    }
}
