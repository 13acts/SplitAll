package com.splitall.app

import com.splitall.app.data.db.ExpenseWithDetails
import com.splitall.app.data.db.entity.ExpenseEntity
import com.splitall.app.data.db.entity.ShareEntity
import com.splitall.app.data.model.SplitMethod
import com.splitall.app.data.repository.resolvedShares
import com.splitall.app.data.repository.toExpenseEntry
import org.junit.Assert.assertEquals
import org.junit.Test

class ExpenseSharePersistenceTest {

    private fun equalExpense(amounts: List<Long>): ExpenseWithDetails {
        val ids = listOf(1L, 2L, 3L)
        return ExpenseWithDetails(
            expense = ExpenseEntity(
                id = 1L,
                groupId = 1L,
                description = "Dinner",
                amountMinor = 500L,
                splitMethod = SplitMethod.EQUAL,
                dateEpochDay = 0L,
            ),
            payments = emptyList(),
            shares = ids.zip(amounts).map { (id, amount) ->
                ShareEntity(expenseId = 1L, memberId = id, exactAmountMinor = amount)
            },
        )
    }

    @Test
    fun `stored rounded equal shares are remembered`() {
        val detail = equalExpense(listOf(166L, 167L, 167L))
        val expected = mapOf(1L to 166L, 2L to 167L, 3L to 167L)

        assertEquals(expected, detail.resolvedShares())
        assertEquals(expected, detail.toExpenseEntry()?.shares)
    }

    @Test
    fun `legacy equal shares keep the original deterministic split`() {
        val detail = equalExpense(listOf(0L, 0L, 0L))
        assertEquals(
            mapOf(1L to 167L, 2L to 167L, 3L to 166L),
            detail.resolvedShares(),
        )
    }
}
