package com.splitall.app.engine

/**
 * Computes per-member balances from expenses and member-to-member transfers.
 *
 * Convention: positive = the member is owed money, negative = the member owes.
 * A transfer from A to B means A paid B back, so A's balance rises and B's falls.
 */
object BalanceCalculator {

    fun compute(
        memberIds: Collection<Long>,
        expenses: List<ExpenseEntry>,
        transfers: List<TransferEntry>,
    ): Map<Long, Long> {
        val balances = memberIds.associateWith { 0L }.toMutableMap()
        for (expense in expenses) {
            for ((memberId, paid) in expense.payments) {
                balances.merge(memberId, paid, Long::plus)
            }
            for ((memberId, owed) in expense.shares) {
                balances.merge(memberId, -owed, Long::plus)
            }
        }
        for (transfer in transfers) {
            balances.merge(transfer.fromMemberId, transfer.amountMinor, Long::plus)
            balances.merge(transfer.toMemberId, -transfer.amountMinor, Long::plus)
        }
        return balances
    }
}
