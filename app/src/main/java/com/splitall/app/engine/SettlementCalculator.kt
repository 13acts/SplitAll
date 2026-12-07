package com.splitall.app.engine

/**
 * Given per-member balances (positive = is owed money, negative = owes money),
 * computes a short list of transfers that settles everything up.
 */
object SettlementCalculator {

    data class Settlement(
        val fromMemberId: Long,
        val toMemberId: Long,
        val amountMinor: Long,
    )

    fun computeSettlements(balances: Map<Long, Long>): List<Settlement> {
        val debtors = ArrayDeque<Pair<Long, Long>>() // memberId to amountToPay (positive)
        val creditors = ArrayDeque<Pair<Long, Long>>() // memberId to amountToReceive (positive)
        balances
            .filter { it.value != 0L }
            .forEach { (memberId, balance) ->
                if (balance < 0) debtors.add(memberId to -balance) else creditors.add(memberId to balance)
            }
        // Greedy: repeatedly match the largest debtor with the largest creditor.
        val sortedDebtors = ArrayDeque(debtors.sortedByDescending { it.second })
        val sortedCreditors = ArrayDeque(creditors.sortedByDescending { it.second })

        val settlements = mutableListOf<Settlement>()
        while (sortedDebtors.isNotEmpty() && sortedCreditors.isNotEmpty()) {
            val (debtorId, debt) = sortedDebtors.removeFirst()
            val (creditorId, credit) = sortedCreditors.removeFirst()
            val payment = minOf(debt, credit)
            settlements += Settlement(debtorId, creditorId, payment)
            val remainingDebt = debt - payment
            val remainingCredit = credit - payment
            if (remainingDebt > 0) sortedDebtors.addFirst(debtorId to remainingDebt)
            if (remainingCredit > 0) sortedCreditors.addFirst(creditorId to remainingCredit)
        }
        return settlements
    }
}
