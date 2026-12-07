package com.splitall.app

import com.splitall.app.engine.Money
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MoneyTest {

    @Test
    fun `parses comma and dot decimals`() {
        assertEquals(1234L, Money.parseToMinor("12,34"))
        assertEquals(1234L, Money.parseToMinor("12.34"))
        assertEquals(1250L, Money.parseToMinor("12.5"))
        assertEquals(1200L, Money.parseToMinor("12"))
    }

    @Test
    fun `ignores whitespace inside the number`() {
        assertEquals(123450L, Money.parseToMinor(" 1 234,5 "))
    }

    @Test
    fun `rejects malformed amounts`() {
        assertNull(Money.parseToMinor(""))
        assertNull(Money.parseToMinor("abc"))
        assertNull(Money.parseToMinor("1,2,3"))
        assertNull(Money.parseToMinor("12,345"))
        assertNull(Money.parseToMinor("0"))
    }

    @Test
    fun `input formatting round-trips through the parser`() {
        for (minor in listOf(1L, 99L, 100L, 1234L, 1_000_000L)) {
            assertEquals(minor, Money.parseToMinor(Money.formatMinorForInput(minor)))
        }
    }

    @Test
    fun `percent input formatting round-trips`() {
        for (bp in listOf(0L, 1L, 50L, 3350L, 3334L, 5000L, 10000L)) {
            assertEquals(bp, Money.parsePercentToBp(Money.formatPercentForInput(bp)))
        }
    }

    @Test
    fun `percent input formatting drops trailing zeros`() {
        assertEquals("50", Money.formatPercentForInput(5000L))
        assertEquals("33,5", Money.formatPercentForInput(3350L).replace('.', ','))
        assertEquals("33,34", Money.formatPercentForInput(3334L).replace('.', ','))
    }

    @Test
    fun `parses percent strings`() {
        assertEquals(3350L, Money.parsePercentToBp("33,5"))
        assertEquals(3350L, Money.parsePercentToBp("33.5"))
        assertEquals(3400L, Money.parsePercentToBp("34"))
        assertEquals(10000L, Money.parsePercentToBp("100"))
    }

    @Test
    fun `rejects malformed percents`() {
        assertNull(Money.parsePercentToBp(""))
        assertNull(Money.parsePercentToBp("abc"))
        assertNull(Money.parsePercentToBp("1,2,3"))
        assertNull(Money.parsePercentToBp("33,333"))
    }
}
