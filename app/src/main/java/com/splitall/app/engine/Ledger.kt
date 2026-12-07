package com.splitall.app.engine

/**
 * Pure ledger entries shared by balance and summary computation.
 * They are produced from the database rows by the repository mappers,
 * so the engine stays free of Android and Room types.
 */
data class ExpenseEntry(
    val id: Long,
    val description: String,
    val dateEpochDay: Long,
    val amountMinor: Long,
    /** memberId -> amount paid for this expense. */
    val payments: Map<Long, Long>,
    /** memberId -> amount owed for this expense. */
    val shares: Map<Long, Long>,
    /** Local time of day in minutes (0..1439), or null when unknown. */
    val timeMinutesOfDay: Int? = null,
    val createdAtMillis: Long = 0L,
)

data class TransferEntry(
    val id: Long,
    val fromMemberId: Long,
    val toMemberId: Long,
    val amountMinor: Long,
    val dateEpochDay: Long,
    val note: String,
    val createdAtMillis: Long = 0L,
)
