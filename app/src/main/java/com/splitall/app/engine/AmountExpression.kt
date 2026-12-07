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

    /** Operator glyphs the keypad can insert. */
    private val OPERATOR_CHARS = setOf('+', '−', '-', '×', '*', '÷', '/')

    /**
     * Applies one keypad press to the amount text.
     *
     * Digits and the decimal separator append directly, operators and
     * parentheses are spaced so the result stays readable, and a few obvious
     * mistakes are absorbed (a second decimal separator in the same number, a
     * leading binary operator, a duplicate operator). The result always stays
     * within [MAX_LENGTH] characters.
     */
    fun appendKey(text: String, key: String, decimalSeparator: Char = ','): String {
        val result = when {
            key.length == 1 && key[0].isDigit() -> text + key
            key == decimalSeparator.toString() || key == "," || key == "." ->
                appendDecimal(text, decimalSeparator)

            key.length == 1 && key[0] in OPERATOR_CHARS -> appendOperator(text, key[0])
            key == "(" || key == ")" -> appendParenthesis(text, key[0])
            else -> text
        }
        return result.take(MAX_LENGTH)
    }

    private fun appendDecimal(text: String, separator: Char): String {
        if (text.isEmpty()) return "0$separator"
        val trimmed = text.trimEnd()
        val last = trimmed.lastOrNull() ?: return "0$separator"
        if (last == ')') return text
        if (last == '(') return "${trimmed}0$separator"
        if (last in OPERATOR_CHARS) return "$trimmed 0$separator"
        val segment = trimmed.takeLastWhile {
            it !in OPERATOR_CHARS && it != '(' && it != ')' && it != ' '
        }
        if (segment.contains('.') || segment.contains(',')) return text
        return text + separator
    }

    private fun appendOperator(text: String, operator: Char): String {
        val normalized = when (operator) {
            '*' -> '×'
            '/' -> '÷'
            '-' -> '−'
            else -> operator
        }
        val base = text.trimEnd()
        if (base.isEmpty()) {
            return if (normalized == '−') "−" else ""
        }
        if (base.length == 1 && base[0] == '−') {
            return if (normalized == '−') "−" else ""
        }
        val last = base.last()
        if (last == '(') {
            return if (normalized == '−') "$base−" else base
        }
        if (last in OPERATOR_CHARS) {
            return base.dropLast(1).trimEnd() + " $normalized "
        }
        return "$base $normalized "
    }

    private fun appendParenthesis(text: String, paren: Char): String {
        val base = text.trimEnd()
        return when (paren) {
            '(' -> when {
                base.isEmpty() -> "("
                text.last().isWhitespace() -> "$text("
                base.last() in OPERATOR_CHARS -> "$base ("
                else -> base
            }

            ')' -> {
                val open = base.count { it == '(' }
                val close = base.count { it == ')' }
                val hasValue = base.isNotEmpty() && (base.last().isDigit() || base.last() == ')')
                if (hasValue && open > close) "$base)" else base
            }

            else -> base
        }
    }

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
