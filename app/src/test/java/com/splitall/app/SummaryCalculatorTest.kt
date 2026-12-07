package com.splitall.app

import com.splitall.app.engine.ExpenseEntry
import com.splitall.app.engine.SummaryCalculator
import com.splitall.app.engine.TransferEntry
import org.junit.Assert.assertEquals
import org.junit.Test

class SummaryCalculatorTest {

    private fun expense(
        id: Long,
        amount: Long,
        paidBy: Map<Long, Long>,
        shares: Map<Long, Long>,
    ) = ExpenseEntry(
        id = id,
        description = "expense $id",
        dateEpochDay = 0,
        amountMinor = amount,
        payments = paidBy,
        shares = shares,
    )

    private fun transfer(id: Long, from: Long, to: Long, amount: Long) =
        TransferEntry(
            id = id,
            fromMemberId = from,
            toMemberId = to,
            amountMinor = amount,
            dateEpochDay = 0,
            note = "",
        )

    @Test
    fun `per member paid share and net`() {
        val summary = SummaryCalculator.compute(
            memberIds = listOf(1L, 2L),
            expenses = listOf(
                expense(1, 10_00, mapOf(1L to 10_00), mapOf(1L to 4_00, 2L to 6_00)),
            ),
            transfers = emptyList(),
        )
        val line1 = summary.memberLines.first { it.memberId == 1L }
        val line2 = summary.memberLines.first { it.memberId == 2L }

        assertEquals(10_00L, line1.paidMinor)
        assertEquals(4_00L, line1.shareMinor)
        assertEquals(6_00L, line1.netMinor)

        assertEquals(0L, line2.paidMinor)
        assertEquals(6_00L, line2.shareMinor)
        assertEquals(-6_00L, line2.netMinor)
    }

    @Test
    fun `transfers move the net without touching paid or share`() {
        val summary = SummaryCalculator.compute(
            memberIds = listOf(1L, 2L),
            expenses = listOf(
                expense(1, 10_00, mapOf(1L to 10_00), mapOf(1L to 4_00, 2L to 6_00)),
            ),
            transfers = listOf(transfer(1, from = 2L, to = 1L, amount = 6_00)),
        )
        val line1 = summary.memberLines.first { it.memberId == 1L }
        val line2 = summary.memberLines.first { it.memberId == 2L }

        assertEquals(10_00L, line1.paidMinor)
        assertEquals(4_00L, line1.shareMinor)
        assertEquals(6_00L, line1.receivedMinor)
        assertEquals(0L, line1.netMinor)

        assertEquals(6_00L, line2.sentMinor)
        assertEquals(0L, line2.netMinor)
    }

    @Test
    fun `net always sums to zero`() {
        val summary = SummaryCalculator.compute(
            memberIds = listOf(1L, 2L, 3L),
            expenses = listOf(
                expense(1, 30_00, mapOf(1L to 30_00), mapOf(1L to 10_00, 2L to 10_00, 3L to 10_00)),
                expense(2, 9_00, mapOf(2L to 9_00), mapOf(1L to 3_00, 2L to 3_00, 3L to 3_00)),
            ),
            transfers = listOf(transfer(1, from = 3L, to = 1L, amount = 7_00)),
        )
        assertEquals(0L, summary.memberLines.sumOf { it.netMinor })
    }

    @Test
    fun `totals aggregate expenses and transfers`() {
        val summary = SummaryCalculator.compute(
            memberIds = listOf(1L, 2L),
            expenses = listOf(
                expense(1, 10_00, mapOf(1L to 10_00), mapOf(1L to 5_00, 2L to 5_00)),
                expense(2, 4_00, mapOf(2L to 4_00), mapOf(1L to 2_00, 2L to 2_00)),
            ),
            transfers = listOf(transfer(1, from = 2L, to = 1L, amount = 3_00)),
        )
        assertEquals(14_00L, summary.totalSpentMinor)
        assertEquals(14_00L, summary.totalPaidMinor)
        assertEquals(3_00L, summary.totalTransferredMinor)
        assertEquals(2, summary.expenseLines.size)
        assertEquals(1, summary.transferLines.size)
    }

    @Test
    fun `empty group produces zero lines`() {
        val summary = SummaryCalculator.compute(emptyList(), emptyList(), emptyList())
        assertEquals(0, summary.memberLines.size)
        assertEquals(0L, summary.totalSpentMinor)
        assertEquals(0L, summary.totalTransferredMinor)
    }
}
