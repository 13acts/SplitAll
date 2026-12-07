package com.splitall.app.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.splitall.app.data.db.entity.ExpenseEntity
import com.splitall.app.data.db.entity.PaymentEntity
import com.splitall.app.data.db.entity.ShareEntity
import com.splitall.app.data.db.ExpenseWithDetails
import kotlinx.coroutines.flow.Flow

@Dao
interface ExpenseDao {

    @Transaction
    @Query("SELECT * FROM expenses WHERE groupId = :groupId ORDER BY dateEpochDay DESC, createdAt DESC")
    fun observeForGroup(groupId: Long): Flow<List<ExpenseWithDetails>>

    @Transaction
    @Query("SELECT * FROM expenses WHERE id = :id")
    suspend fun getWithDetails(id: Long): ExpenseWithDetails?

    @Transaction
    @Query("SELECT * FROM expenses WHERE groupId = :groupId ORDER BY dateEpochDay DESC, createdAt DESC")
    suspend fun getWithDetailsForGroup(groupId: Long): List<ExpenseWithDetails>

    @Query("SELECT * FROM expenses ORDER BY id")
    suspend fun getAllOnce(): List<ExpenseEntity>

    @Query("SELECT * FROM payments ORDER BY id")
    suspend fun getAllPaymentsOnce(): List<PaymentEntity>

    @Query("SELECT * FROM shares ORDER BY id")
    suspend fun getAllSharesOnce(): List<ShareEntity>

    @Insert
    suspend fun insert(expense: ExpenseEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllReplacing(expenses: List<ExpenseEntity>)

    @Update
    suspend fun update(expense: ExpenseEntity)

    @Query("DELETE FROM expenses WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM expenses")
    suspend fun clearAll()

    @Insert
    suspend fun insertPayments(payments: List<PaymentEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPaymentsReplacing(payments: List<PaymentEntity>)

    @Insert
    suspend fun insertShares(shares: List<ShareEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSharesReplacing(shares: List<ShareEntity>)

    @Query("DELETE FROM payments WHERE expenseId = :expenseId")
    suspend fun deletePaymentsFor(expenseId: Long)

    @Query("DELETE FROM shares WHERE expenseId = :expenseId")
    suspend fun deleteSharesFor(expenseId: Long)

    @Query("DELETE FROM payments")
    suspend fun clearPayments()

    @Query("DELETE FROM shares")
    suspend fun clearShares()

    @Transaction
    suspend fun insertExpenseWithDetails(
        expense: ExpenseEntity,
        payments: List<PaymentEntity>,
        shares: List<ShareEntity>,
    ): Long {
        val id = insert(expense)
        if (payments.isNotEmpty()) insertPayments(payments.map { it.copy(expenseId = id) })
        if (shares.isNotEmpty()) insertShares(shares.map { it.copy(expenseId = id) })
        return id
    }

    @Transaction
    suspend fun updateExpenseWithDetails(
        expense: ExpenseEntity,
        payments: List<PaymentEntity>,
        shares: List<ShareEntity>,
    ) {
        update(expense)
        deletePaymentsFor(expense.id)
        deleteSharesFor(expense.id)
        if (payments.isNotEmpty()) insertPayments(payments)
        if (shares.isNotEmpty()) insertShares(shares)
    }
}
