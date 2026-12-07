package com.splitall.app

import com.splitall.app.engine.BalanceCalculator
import com.splitall.app.engine.ExpenseEntry
import com.splitall.app.engine.TransferEntry
import org.junit.Assert.assertEquals
import org.junit.Test

class BalanceCalculatorTest {

    private fun expense(
        amount: Long,
        paidBy: Map<Long, Long>,
        shares: Map<Long, Long>,
        id: Long = 1,
    ) = ExpenseEntry(
        id = id,
        description = "expense $id",
        dateEpochDay = 0,
        amountMinor = amount,
        payments = paidBy,
        shares = shares,
    )

    private fun transfer(from: Long, to: Long, amount: Long, id: Long = 1) =
        TransferEntry(
            id = id,
            fromMemberId = from,
            toMemberId = to,
            amountMinor = amount,
            dateEpochDay = 0,
            note = "",
        )

    @Test
    fun `expense alone gives the payer a positive balance`() {
        val balances = BalanceCalculator.compute(
            memberIds = listOf(1L, 2L),
            expenses = listOf(expense(10_00, mapOf(1L to 10_00), mapOf(1L to 5_00, 2L to 5_00))),
            transfers = emptyList(),
        )
        assertEquals(mapOf(1L to 5_00L, 2L to -5_00L), balances)
    }

    @Test
    fun `transfer cancels the debt`() {
        val balances = BalanceCalculator.compute(
            memberIds = listOf(1L, 2L),
            expenses = listOf(expense(10_00, mapOf(1L to 10_00), mapOf(1L to 5_00, 2L to 5_00))),
            transfers = listOf(transfer(from = 2L, to = 1L, amount = 5_00)),
        )
        assertEquals(mapOf(1L to 0L, 2L to 0L), balances)
    }

    @Test
    fun `partial transfer leaves the remainder`() {
        val balances = BalanceCalculator.compute(
            memberIds = listOf(1L, 2L),
            expenses = listOf(expense(10_00, mapOf(1L to 10_00), mapOf(1L to 5_00, 2L to 5_00))),
            transfers = listOf(transfer(from = 2L, to = 1L, amount = 2_00)),
        )
        assertEquals(mapOf(1L to 3_00L, 2L to -3_00L), balances)
    }

    @Test
    fun `overpayment flips the balance`() {
        val balances = BalanceCalculator.compute(
            memberIds = listOf(1L, 2L),
            expenses = listOf(expense(10_00, mapOf(1L to 10_00), mapOf(1L to 5_00, 2L to 5_00))),
            transfers = listOf(transfer(from = 2L, to = 1L, amount = 7_00)),
        )
        assertEquals(mapOf(1L to -2_00L, 2L to 2_00L), balances)
    }

    @Test
    fun `transfers between uninvolved members still count`() {
        val balances = BalanceCalculator.compute(
            memberIds = listOf(1L, 2L, 3L),
            expenses = emptyList(),
            transfers = listOf(transfer(from = 3L, to = 1L, amount = 4_00)),
        )
        assertEquals(mapOf(1L to -4_00L, 2L to 0L, 3L to 4_00L), balances)
    }

    @Test
    fun `several expenses and transfers stay balanced`() {
        val balances = BalanceCalculator.compute(
            memberIds = listOf(1L, 2L, 3L),
            expenses = listOf(
                expense(30_00, mapOf(1L to 30_00), mapOf(1L to 10_00, 2L to 10_00, 3L to 10_00), id = 1),
                expense(9_00, mapOf(2L to 9_00), mapOf(1L to 3_00, 2L to 3_00, 3L to 3_00), id = 2),
            ),
            transfers = listOf(
                transfer(from = 3L, to = 1L, amount = 7_00, id = 1),
                transfer(from = 2L, to = 3L, amount = 2_00, id = 2),
            ),
        )
        assertEquals(0L, balances.values.sum())
    }
}
