package com.splitall.app.engine

/**
 * Builds the data behind the summary screen and the PDF export:
 * one line per member (paid / share / settled / net), per expense and per transfer.
 */
object SummaryCalculator {

    data class MemberLine(
        val memberId: Long,
        val paidMinor: Long,
        val shareMinor: Long,
        val sentMinor: Long,
        val receivedMinor: Long,
    ) {
        val netMinor: Long get() = paidMinor - shareMinor + sentMinor - receivedMinor
    }

    data class Summary(
        val memberLines: List<MemberLine>,
        val expenseLines: List<ExpenseEntry>,
        val transferLines: List<TransferEntry>,
    ) {
        val totalSpentMinor: Long get() = expenseLines.sumOf { it.amountMinor }
        val totalPaidMinor: Long get() = memberLines.sumOf { it.paidMinor }
        val totalTransferredMinor: Long get() = transferLines.sumOf { it.amountMinor }

        companion object {
            fun empty() = Summary(emptyList(), emptyList(), emptyList())
        }
    }

    fun compute(
        memberIds: Collection<Long>,
        expenses: List<ExpenseEntry>,
        transfers: List<TransferEntry>,
    ): Summary {
        val paid = mutableMapOf<Long, Long>()
        val share = mutableMapOf<Long, Long>()
        val sent = mutableMapOf<Long, Long>()
        val received = mutableMapOf<Long, Long>()

        for (expense in expenses) {
            expense.payments.forEach { (id, amount) -> paid.merge(id, amount, Long::plus) }
            expense.shares.forEach { (id, amount) -> share.merge(id, amount, Long::plus) }
        }
        for (transfer in transfers) {
            sent.merge(transfer.fromMemberId, transfer.amountMinor, Long::plus)
            received.merge(transfer.toMemberId, transfer.amountMinor, Long::plus)
        }

        val lines = memberIds.map { id ->
            MemberLine(
                memberId = id,
                paidMinor = paid[id] ?: 0L,
                shareMinor = share[id] ?: 0L,
                sentMinor = sent[id] ?: 0L,
                receivedMinor = received[id] ?: 0L,
            )
        }
        return Summary(lines, expenses, transfers)
    }
}
