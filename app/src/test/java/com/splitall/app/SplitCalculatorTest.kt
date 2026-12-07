package com.splitall.app

import com.splitall.app.engine.Money
import com.splitall.app.engine.SplitCalculator
import com.splitall.app.engine.SplitSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class SplitCalculatorTest {

    private fun ids(n: Int): List<Long> = (1L..n.toLong()).toList()

    // ---------- EQUAL ----------

    @Test
    fun `equal split divides evenly`() {
        val split = SplitCalculator.calculate(10_00L, SplitSpec.Equal(ids(2)))
        assertEquals(mapOf(1L to 5_00L, 2L to 5_00L), split)
    }

    @Test
    fun `equal split with remainder loses no cents`() {
        val split = SplitCalculator.calculate(10_00L, SplitSpec.Equal(ids(3)))
        assertEquals(10_00L, split.values.sum())
        assertEquals(3, split.size)
        // 334, 333, 333
        assertEquals(listOf(334L, 333L, 333L), split.values.sortedDescending())
    }

    @Test
    fun `equal split of 1 cent between 3 people`() {
        val split = SplitCalculator.calculate(1L, SplitSpec.Equal(ids(3)))
        assertEquals(1L, split.values.sum())
        assertEquals(listOf(1L, 0L, 0L), split.values.sortedDescending())
    }

    @Test
    fun `equal split with zero participants throws`() {
        assertThrows(IllegalArgumentException::class.java) {
            SplitCalculator.calculate(10_00L, SplitSpec.Equal(emptyList()))
        }
    }

    // ---------- EXACT ----------

    @Test
    fun `exact split uses given amounts`() {
        val split = SplitCalculator.calculate(
            10_00L,
            SplitSpec.Exact(mapOf(1L to 2_50L, 2L to 7_50L)),
        )
        assertEquals(mapOf(1L to 2_50L, 2L to 7_50L), split)
    }

    @Test
    fun `exact split with wrong sum throws`() {
        assertThrows(IllegalArgumentException::class.java) {
            SplitCalculator.calculate(10_00L, SplitSpec.Exact(mapOf(1L to 2_50L, 2L to 7_00L)))
        }
    }

    @Test
    fun `exact split with zero total throws`() {
        assertThrows(IllegalArgumentException::class.java) {
            SplitCalculator.calculate(0L, SplitSpec.Exact(mapOf(1L to 0L)))
        }
    }

    // ---------- SHARES ----------

    @Test
    fun `shares split proportional`() {
        val split = SplitCalculator.calculate(
            9_00L,
            SplitSpec.Shares(mapOf(1L to 2L, 2L to 1L)),
        )
        assertEquals(mapOf(1L to 6_00L, 2L to 3_00L), split)
    }

    @Test
    fun `shares split with remainder loses no cents`() {
        val split = SplitCalculator.calculate(
            10_00L,
            SplitSpec.Shares(mapOf(1L to 2L, 2L to 2L, 3L to 1L)),
        )
        assertEquals(10_00L, split.values.sum())
        // 400, 400, 200 with no remainder
        assertEquals(mapOf(1L to 4_00L, 2L to 4_00L, 3L to 2_00L), split)
    }

    @Test
    fun `shares split with awkward remainder loses no cents`() {
        val split = SplitCalculator.calculate(
            10_00L,
            SplitSpec.Shares(mapOf(1L to 3L, 2L to 3L, 3L to 3L)),
        )
        assertEquals(10_00L, split.values.sum())
        // 333.33 each -> 333, 333, 333 + 1 cent to the first
        assertEquals(listOf(334L, 333L, 333L), split.values.sortedDescending())
    }

    @Test
    fun `shares split with all zero weights throws`() {
        assertThrows(IllegalArgumentException::class.java) {
            SplitCalculator.calculate(10_00L, SplitSpec.Shares(mapOf(1L to 0L, 2L to 0L)))
        }
    }

    // ---------- PERCENT ----------

    @Test
    fun `percent split basic`() {
        val split = SplitCalculator.calculate(
            10_00L,
            SplitSpec.Percent(mapOf(1L to 5_000L, 2L to 5_000L)),
        )
        assertEquals(mapOf(1L to 5_00L, 2L to 5_00L), split)
    }

    @Test
    fun `percent split with fractional percents loses no cents`() {
        val split = SplitCalculator.calculate(
            10_00L,
            SplitSpec.Percent(mapOf(1L to 3_335L, 2L to 3_330L, 3L to 3_335L)),
        )
        assertEquals(10_00L, split.values.sum())
    }

    @Test
    fun `percent split not summing to 100 throws`() {
        assertThrows(IllegalArgumentException::class.java) {
            SplitCalculator.calculate(
                10_00L,
                SplitSpec.Percent(mapOf(1L to 5_000L, 2L to 4_999L)),
            )
        }
    }

    // ---------- Money parsing ----------

    @Test
    fun `money parsing accepts dot and comma`() {
        assertEquals(12_34L, Money.parseToMinor("12.34"))
        assertEquals(12_34L, Money.parseToMinor("12,34"))
        assertEquals(12_00L, Money.parseToMinor("12"))
        assertEquals(12_50L, Money.parseToMinor("12,5"))
        assertEquals(5L, Money.parseToMinor("0.05"))
        assertEquals(1_00L, Money.parseToMinor(" 1 "))
    }

    @Test
    fun `money parsing rejects junk`() {
        assertEquals(null, Money.parseToMinor(""))
        assertEquals(null, Money.parseToMinor("abc"))
        assertEquals(null, Money.parseToMinor("1.2.3"))
        assertEquals(null, Money.parseToMinor("12,345"))
        assertEquals(null, Money.parseToMinor("-5"))
        assertEquals(null, Money.parseToMinor("0"))
        assertEquals(null, Money.parseToMinor("999999999999999"))
    }
}
