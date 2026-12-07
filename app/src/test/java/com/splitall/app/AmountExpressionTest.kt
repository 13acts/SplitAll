package com.splitall.app

import com.splitall.app.engine.AmountExpression
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AmountExpressionTest {

    @Test
    fun `evaluates plain numbers`() {
        assertEquals(1500L, AmountExpression.evaluateToMinor("15"))
        assertEquals(1250L, AmountExpression.evaluateToMinor("12,50"))
        assertEquals(1250L, AmountExpression.evaluateToMinor("12.5"))
    }

    @Test
    fun `adds and subtracts`() {
        assertEquals(1800L, AmountExpression.evaluateToMinor("15 + 3"))
        assertEquals(1200L, AmountExpression.evaluateToMinor("15-3"))
        assertEquals(250L, AmountExpression.evaluateToMinor("10 - 7,5"))
    }

    @Test
    fun `multiplies and divides`() {
        assertEquals(4500L, AmountExpression.evaluateToMinor("15 * 3"))
        assertEquals(500L, AmountExpression.evaluateToMinor("15 / 3"))
        assertEquals(3000L, AmountExpression.evaluateToMinor("3×10"))
        assertEquals(400L, AmountExpression.evaluateToMinor("10÷2,5"))
    }

    @Test
    fun `respects precedence and parentheses`() {
        assertEquals(900L, AmountExpression.evaluateToMinor("2 + 3 * 4 - 5"))
        assertEquals(2000L, AmountExpression.evaluateToMinor("(2 + 3) * 4"))
        assertEquals(1000L, AmountExpression.evaluateToMinor("((10))"))
        assertEquals(900L, AmountExpression.evaluateToMinor("-(3 - 12)"))
    }

    @Test
    fun `supports unary signs and a leading equals`() {
        assertEquals(500L, AmountExpression.evaluateToMinor("−5 + 10"))
        assertEquals(500L, AmountExpression.evaluateToMinor("+5"))
        assertEquals(1500L, AmountExpression.evaluateToMinor("= 15"))
    }

    @Test
    fun `rounds half up to cents at the end`() {
        assertEquals(33L, AmountExpression.evaluateToMinor("1 / 3"))
        assertEquals(67L, AmountExpression.evaluateToMinor("2 / 3"))
        assertEquals(13L, AmountExpression.evaluateToMinor("1 / 8"))
        assertEquals(38L, AmountExpression.evaluateToMinor("3 / 8"))
    }

    @Test
    fun `rejects invalid expressions`() {
        assertNull(AmountExpression.evaluateToMinor(""))
        assertNull(AmountExpression.evaluateToMinor("abc"))
        assertNull(AmountExpression.evaluateToMinor("1 +"))
        assertNull(AmountExpression.evaluateToMinor("(1 + 2"))
        assertNull(AmountExpression.evaluateToMinor("1..2"))
        assertNull(AmountExpression.evaluateToMinor("1 / 0"))
        assertNull(AmountExpression.evaluateToMinor("2 *"))
        assertNull(AmountExpression.evaluateToMinor("1,234"))
    }

    @Test
    fun `rejects zero negative and oversized results`() {
        assertNull(AmountExpression.evaluateToMinor("0"))
        assertNull(AmountExpression.evaluateToMinor("5 - 10"))
        assertNull(AmountExpression.evaluateToMinor("1000000000000"))
    }

    @Test
    fun `rejects overlong input`() {
        assertNull(AmountExpression.evaluateToMinor("1+".repeat(40) + "1"))
    }

    @Test
    fun `keypad appends digits and spaced operators`() {
        var text = ""
        text = AmountExpression.appendKey(text, "1")
        text = AmountExpression.appendKey(text, "5")
        assertEquals("15", text)
        text = AmountExpression.appendKey(text, "+")
        assertEquals("15 + ", text)
        text = AmountExpression.appendKey(text, "3")
        assertEquals("15 + 3", text)
        assertEquals(1800L, AmountExpression.evaluateToMinor(text))
    }

    @Test
    fun `keypad replaces a duplicate operator`() {
        assertEquals("15 × ", AmountExpression.appendKey("15 + ", "×"))
        assertEquals("15 ÷ ", AmountExpression.appendKey("15 ×", "÷"))
        assertEquals("−", AmountExpression.appendKey("", "−"))
        assertEquals("", AmountExpression.appendKey("", "+"))
    }

    @Test
    fun `keypad allows one decimal separator per number`() {
        assertEquals("12,", AmountExpression.appendKey("12", ","))
        assertEquals("12,5", AmountExpression.appendKey("12,", "5"))
        assertEquals("12,5", AmountExpression.appendKey("12,5", ","))
        assertEquals("15 + 0,", AmountExpression.appendKey("15 + ", ","))
        assertEquals("0,", AmountExpression.appendKey("", ","))
        assertEquals("(0,", AmountExpression.appendKey("(", ","))
    }

    @Test
    fun `keypad only closes parentheses after a value`() {
        assertEquals("(", AmountExpression.appendKey("", "("))
        assertEquals("15 × (", AmountExpression.appendKey("15 × ", "("))
        assertEquals("15", AmountExpression.appendKey("15", "("))
        assertEquals("(15)", AmountExpression.appendKey("(15", ")"))
        assertEquals("(15)", AmountExpression.appendKey("(15)", ")"))
    }

    @Test
    fun `keypad caps the input length`() {
        var text = ""
        repeat(70) { text = AmountExpression.appendKey(text, "9") }
        assertEquals(60, text.length)
    }
}
