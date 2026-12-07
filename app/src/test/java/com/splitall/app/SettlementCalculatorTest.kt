package com.splitall.app

import com.splitall.app.engine.SettlementCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SettlementCalculatorTest {

    @Test
    fun `one creditor and two debtors`() {
        val balances = mapOf(1L to 30_00L, 2L to -20_00L, 3L to -10_00L)
        val settlements = SettlementCalculator.computeSettlements(balances)

        assertEquals(2, settlements.size)
        assertEquals(30_00L, settlements.sumOf { it.amountMinor })
        assertTrue(settlements.all { it.toMemberId == 1L })
    }

    @Test
    fun `everyone settled means no transfers`() {
        val balances = mapOf(1L to 0L, 2L to 0L)
        assertEquals(
            emptyList<SettlementCalculator.Settlement>(),
            SettlementCalculator.computeSettlements(balances),
        )
    }

    @Test
    fun `cycle nets out`() {
        // A owes B 10, B owes C 10, C owes A 10 -> everything cancels.
        val balances = mapOf(1L to 0L, 2L to 0L, 3L to 0L)
        val settlements = SettlementCalculator.computeSettlements(balances)
        assertTrue(settlements.isEmpty())
    }

    @Test
    fun `partial cycle nets to one transfer`() {
        // Raw: A owes B 10, B owes A 4 -> net: A owes B 6.
        val balances = mapOf(1L to -6_00L, 2L to 6_00L)
        val settlements = SettlementCalculator.computeSettlements(balances)

        assertEquals(1, settlements.size)
        assertEquals(SettlementCalculator.Settlement(1L, 2L, 6_00L), settlements.first())
    }

    @Test
    fun `amounts always fully transfer`() {
        val balances = mapOf(
            1L to 13_37L,
            2L to -5_00L,
            3L to -8_37L,
            4L to 0L,
        )
        val settlements = SettlementCalculator.computeSettlements(balances)
        assertEquals(13_37L, settlements.sumOf { it.amountMinor })
        // No member with zero balance appears.
        assertTrue(settlements.none { it.fromMemberId == 4L || it.toMemberId == 4L })
        // At most n-1 transfers.
        assertTrue(settlements.size <= balances.size - 1)
    }

    @Test
    fun `large group settles with at most n-1 transfers`() {
        val balances = mapOf(
            1L to 9_00L,
            2L to -1_00L,
            3L to -2_00L,
            4L to -3_00L,
            5L to -3_00L,
        )
        val settlements = SettlementCalculator.computeSettlements(balances)
        assertEquals(9_00L, settlements.sumOf { it.amountMinor })
        assertTrue(settlements.size <= 4)
    }
}
