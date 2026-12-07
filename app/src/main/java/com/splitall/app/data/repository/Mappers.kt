package com.splitall.app.data.repository

import com.splitall.app.data.db.ExpenseWithDetails
import com.splitall.app.data.db.entity.TransferEntity
import com.splitall.app.data.model.SplitMethod
import com.splitall.app.engine.ExpenseEntry
import com.splitall.app.engine.SplitCalculator
import com.splitall.app.engine.SplitSpec
import com.splitall.app.engine.TransferEntry

/** Maps database rows into pure engine specs. */
fun ExpenseWithDetails.toSplitSpec(): SplitSpec = when (expense.splitMethod) {
    SplitMethod.EQUAL -> SplitSpec.Equal(shares.map { it.memberId })
    SplitMethod.EXACT -> SplitSpec.Exact(shares.associate { it.memberId to it.exactAmountMinor })
    SplitMethod.SHARES -> SplitSpec.Shares(shares.associate { it.memberId to it.weight })
    SplitMethod.PERCENT -> SplitSpec.Percent(shares.associate { it.memberId to it.percentBp })
}

/**
 * Converts an expense row into a ledger entry. Returns null for a corrupt
 * expense (invalid split data) instead of breaking the whole stream.
 */
fun ExpenseWithDetails.toExpenseEntry(): ExpenseEntry? = try {
    ExpenseEntry(
        id = expense.id,
        description = expense.description,
        dateEpochDay = expense.dateEpochDay,
        amountMinor = expense.amountMinor,
        payments = payments.associate { it.memberId to it.amountMinor },
        shares = SplitCalculator.calculate(expense.amountMinor, toSplitSpec()),
        timeMinutesOfDay = expense.timeMinutesOfDay,
        createdAtMillis = expense.createdAt,
    )
} catch (_: IllegalArgumentException) {
    null
}

fun TransferEntity.toTransferEntry(): TransferEntry = TransferEntry(
    id = id,
    fromMemberId = fromMemberId,
    toMemberId = toMemberId,
    amountMinor = amountMinor,
    dateEpochDay = dateEpochDay,
    note = note,
    createdAtMillis = createdAt,
)
