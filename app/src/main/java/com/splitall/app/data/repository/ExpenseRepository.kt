package com.splitall.app.data.repository

import com.splitall.app.data.db.SplitAllDatabase
import com.splitall.app.data.db.entity.ExpenseEntity
import com.splitall.app.data.db.entity.PaymentEntity
import com.splitall.app.data.db.entity.ShareEntity
import com.splitall.app.data.db.ExpenseWithDetails
import kotlinx.coroutines.flow.Flow

class ExpenseRepository(private val db: SplitAllDatabase) {

    fun observeExpenses(groupId: Long): Flow<List<ExpenseWithDetails>> =
        db.expenseDao().observeForGroup(groupId)

    suspend fun getExpenseWithDetails(expenseId: Long): ExpenseWithDetails? =
        db.expenseDao().getWithDetails(expenseId)

    suspend fun getExpenses(groupId: Long): List<ExpenseWithDetails> =
        db.expenseDao().getWithDetailsForGroup(groupId)

    /**
     * Inserts or updates the expense together with its payments and shares
     * in a single transaction.
     */
    suspend fun saveExpense(
        expense: ExpenseEntity,
        payments: List<PaymentEntity>,
        shares: List<ShareEntity>,
    ) {
        if (expense.id == 0L) {
            db.expenseDao().insertExpenseWithDetails(expense, payments, shares)
        } else {
            db.expenseDao().updateExpenseWithDetails(expense, payments, shares)
        }
    }

    suspend fun deleteExpense(expenseId: Long) = db.expenseDao().deleteById(expenseId)
}
