package com.sraddons.util

import java.math.BigDecimal
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.pow

object CalcUtil {
    private val suffixRegex = Regex("""(\d+(?:\.\d+)?)([KkMmBb])""")
    private val tokenRegex = Regex("""\d+(\.\d+)?|[+\-*/x^%()]""")
    private val suffixPowers = mapOf('k' to 3, 'K' to 3, 'm' to 6, 'M' to 6, 'b' to 9, 'B' to 9)
    private val priority =
        mapOf(
            "+" to 1,
            "-" to 1,
            "*" to 2,
            "x" to 2,
            "/" to 2,
            "%" to 2,
            "^" to 3,
        )

    private fun postfix(tokens: List<String>): ArrayDeque<String> {
        val out = ArrayDeque<String>()
        val ops = ArrayDeque<String>()

        for (s in tokens) {
            when {
                s.toDoubleOrNull() != null -> {
                    out += s
                }

                s in priority -> {
                    while (ops.isNotEmpty() && ops.last() != "(") {
                        val t = priority[ops.last()] ?: break
                        val c = priority[s] ?: break
                        if (t > c || (t == c && s != "^")) {
                            out += ops.removeLast()
                        } else {
                            break
                        }
                    }
                    ops += s
                }

                s == "(" -> {
                    ops += s
                }

                s == ")" -> {
                    while (ops.isNotEmpty() && ops.last() != "(") out += ops.removeLast()
                    if (ops.isNotEmpty() && ops.last() == "(") ops.removeLast()
                }
            }
        }

        while (ops.isNotEmpty()) out += ops.removeLast()
        return out
    }

    fun evaluate(expression: String): Double {
        val out = postfix(tokenize(expandSuffixes(expression)))
        val stack = ArrayDeque<Double>()
        for (o in out) {
            o.toDoubleOrNull()?.let {
                stack += it
                continue
            }
            if (o in priority) {
                val b = stack.removeLastOrNull() ?: return Double.NaN
                val a = stack.removeLastOrNull() ?: return Double.NaN
                stack +=
                    when (o) {
                        "+" -> {
                            a + b
                        }

                        "-" -> {
                            a - b
                        }

                        "*", "x" -> {
                            a * b
                        }

                        "/", "%" -> {
                            if (b == 0.0) {
                                Double.NaN
                            } else if (o == "/") {
                                a / b
                            } else {
                                a % b
                            }
                        }

                        "^" -> {
                            a.pow(b)
                        }

                        else -> {
                            0.0
                        }
                    }
            }
        }

        return stack.first()
    }

    // Keep fractions exact until submission, including expressions like 64 / 3 * 3.
    internal fun positiveInt(expression: String): Int? {
        val tokens = quantityTokens(expression) ?: return null
        val stack = ArrayDeque<Pair<BigDecimal, BigDecimal>>()
        return try {
            for (token in postfix(tokens)) {
                if (token !in priority) {
                    stack += token.toBigDecimal() to BigDecimal.ONE
                    continue
                }
                // The left operand is a/b and the right operand is c/d.
                val (c, d) = stack.removeLast()
                val left = stack.removeLast()
                val (a, b) = left
                val (numerator, denominator) =
                    when (token) {
                        "+" -> (a * d + b * c) to (b * d)
                        "-" -> (a * d - b * c) to (b * d)
                        "*", "x" -> (a * c) to (b * d)
                        "/" -> (a * d) to (b * c)
                        "%" -> (a * d).remainder(b * c) to (b * d)
                        "^" -> left.power(c.divide(d).intValueExact()) ?: return null
                        else -> return null
                    }
                // Bound repeated powers before evaluating the next operation.
                if (denominator.signum() == 0 || !numerator.isBounded() || !denominator.isBounded()) return null
                stack += numerator to denominator
            }
            val (numerator, denominator) = stack.single()
            numerator.divide(denominator).intValueExact().takeIf { it > 0 }
        } catch (_: ArithmeticException) {
            null
        }
    }

    private fun Pair<BigDecimal, BigDecimal>.power(exponent: Int): Pair<BigDecimal, BigDecimal>? =
        if (exponent in 0..64) first.pow(exponent) to second.pow(exponent) else null

    private fun BigDecimal.isBounded() = precision() <= 128 && scale() <= 128

    // Unlike chat input, the entire quantity field must match before we send it.
    private fun quantityTokens(expression: String): List<String>? {
        if (expression.isBlank() || expression.first() == ' ' || expression.last() == ' ') return null
        val tokens = mutableListOf<String>()
        var index = 0
        var depth = 0
        var needValue = true
        while (index < expression.length) {
            if (expression[index] == ' ') {
                index++
                continue
            }
            val token = tokenRegex.matchAt(expression, index)?.value ?: return null
            index += token.length
            when {
                token == "(" -> {
                    if (!needValue || depth == 16) return null
                    depth++
                }

                token == ")" -> {
                    if (needValue || depth == 0) return null
                    depth--
                }

                token in priority -> {
                    if (needValue) return null
                    needValue = true
                }

                else -> {
                    if (!needValue) return null
                    needValue = false
                    val exponent = suffixPowers[expression.getOrNull(index)]
                    if (exponent != null) {
                        index++
                        tokens += token.toBigDecimal().movePointRight(exponent).toPlainString()
                        continue
                    }
                }
            }
            tokens += token
        }
        return tokens.takeIf { !needValue && depth == 0 }
    }

    private val intFormat = DecimalFormat("#,###", DecimalFormatSymbols(Locale.US))
    private val decFormat = DecimalFormat("#,###.############", DecimalFormatSymbols(Locale.US))

    fun format(result: Double): String =
        if (result == result.toLong().toDouble()) {
            intFormat.format(result.toLong())
        } else {
            decFormat.format(result)
        }

    private fun expandSuffixes(expression: String): String =
        suffixRegex.replace(expression.replace(" ", "")) { match ->
            val value = match.groupValues[1].toDouble()
            val multiplier = 10.0.pow(suffixPowers.getValue(match.groupValues[2].single()))
            val expanded = value * multiplier
            if (expanded == expanded.toLong().toDouble()) {
                expanded.toLong().toString()
            } else {
                expanded.toString()
            }
        }

    private fun tokenize(expression: String): List<String> {
        val str = tokenRegex.findAll(expression).map { it.value }.toMutableList()
        val tokens = mutableListOf<String>()

        for (i in str.indices) {
            val token = str[i]
            if (token == "") continue

            val unary = i == 0 || str[i - 1] in priority.keys || str[i - 1] == "("

            if (token == "+" && unary) continue

            if (token == "-" && unary) {
                val next = str.getOrNull(i + 1)
                if (next == "(") {
                    tokens += "0"
                    tokens += "-"
                    continue
                }
                tokens += "-${next ?: "0"}"
                str[i + 1] = ""
                continue
            }

            tokens += token
        }

        return tokens
    }
}
