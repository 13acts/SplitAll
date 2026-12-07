package com.splitall.app.engine

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

/**
 * Evaluates a small arithmetic expression typed into the amount field.
 *
 * Supports + - * / ( ), unary +/- and decimals with either a dot or a comma.
 * There is no eval/reflection: a tiny recursive-descent parser keeps this safe
 * and testable. Results are rounded half-up to cents at the very end, so
 * intermediate divisions keep enough precision.
 */
object AmountExpression {

    private const val MAX_LENGTH = 60

    /** Returns the value in minor units, or null when the expression is invalid. */
    fun evaluateToMinor(text: String): Long? {
        val normalized = text.trim()
            .removePrefix("=")
            .trim()
            .replace('−', '-')
            .replace('×', '*')
            .replace('÷', '/')
        if (normalized.isEmpty() || normalized.length > MAX_LENGTH) return null

        val value = try {
            Parser(normalized).parse()
        } catch (_: Exception) {
            return null
        }
        if (value <= BigDecimal.ZERO) return null

        val minor = try {
            value.setScale(2, RoundingMode.HALF_UP)
                .movePointRight(2)
                .longValueExact()
        } catch (_: ArithmeticException) {
            return null
        }
        return if (minor in 1..Money.MAX_MINOR) minor else null
    }

    private class Parser(private val input: String) {
        private var pos = 0

        fun parse(): BigDecimal {
            val value = expression()
            skipSpaces()
            if (pos != input.length) throw IllegalArgumentException("trailing input")
            return value
        }

        private fun expression(): BigDecimal {
            var value = term()
            while (true) {
                skipSpaces()
                when (peek()) {
                    '+' -> {
                        pos++
                        value += term()
                    }

                    '-' -> {
                        pos++
                        value -= term()
                    }

                    else -> return value
                }
            }
        }

        private fun term(): BigDecimal {
            var value = unary()
            while (true) {
                skipSpaces()
                when (peek()) {
                    '*' -> {
                        pos++
                        value *= unary()
                    }

                    '/' -> {
                        pos++
                        val divisor = unary()
                        if (divisor.compareTo(BigDecimal.ZERO) == 0) {
                            throw ArithmeticException("division by zero")
                        }
                        value = value.divide(divisor, MathContext.DECIMAL128)
                    }

                    else -> return value
                }
            }
        }

        private fun unary(): BigDecimal {
            skipSpaces()
            return when (peek()) {
                '+' -> {
                    pos++
                    unary()
                }

                '-' -> {
                    pos++
                    unary().negate()
                }

                '(' -> {
                    pos++
                    val value = expression()
                    skipSpaces()
                    if (peek() != ')') throw IllegalArgumentException("missing )")
                    pos++
                    value
                }

                else -> number()
            }
        }

        private fun number(): BigDecimal {
            skipSpaces()
            val start = pos
            while (pos < input.length) {
                val c = input[pos]
                if (!c.isDigit() && c != '.' && c != ',') break
                pos++
            }
            if (start == pos) throw IllegalArgumentException("number expected")

            val raw = input.substring(start, pos)
            if (raw.count { it == '.' || it == ',' } > 1) {
                throw IllegalArgumentException("bad number")
            }
            val normalized = raw.replace(',', '.')
            if (normalized == ".") throw IllegalArgumentException("bad number")
            if (normalized.substringAfter('.', "").length > 2) {
                throw IllegalArgumentException("too many decimals")
            }
            return try {
                BigDecimal(normalized)
            } catch (_: NumberFormatException) {
                throw IllegalArgumentException("bad number")
            }
        }

        private fun skipSpaces() {
            while (pos < input.length && input[pos].isWhitespace()) pos++
        }

        private fun peek(): Char? = if (pos < input.length) input[pos] else null
    }
}
