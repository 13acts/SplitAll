package com.splitall.app.engine

import java.time.Instant
import java.time.ZoneId

/**
 * Turns ledger entries into the rows of the summary matrix: one row per
 * expense and one per transfer ("Payment"), with a paid/owed pair for every
 * member. Rows are sorted chronologically like a ledger.
 */
object ReportBuilder {

    enum class RowKind { EXPENSE, PAYMENT }

    data class Cell(
        val paidMinor: Long = 0L,
        val owedMinor: Long = 0L,
    ) {
        val netMinor: Long get() = paidMinor - owedMinor
    }

    data class Row(
        val kind: RowKind,
        val id: Long,
        val title: String,
        val amountMinor: Long,
        val payerIds: List<Long>,
        val dateEpochDay: Long,
        /** Local time in minutes, or null when the entry has no time. */
        val timeMinutesOfDay: Int?,
        val createdAtMillis: Long,
        val cells: Map<Long, Cell>,
    ) {
        /** Sort key within a day: explicit time, else the time it was created. */
        val sortMinutes: Int
            get() = timeMinutesOfDay ?: localMinutes(createdAtMillis)
    }

    data class Report(
        val rows: List<Row>,
        val netByMember: Map<Long, Long>,
    ) {
        companion object {
            fun empty() = Report(emptyList(), emptyMap())
        }
    }

    fun build(
        memberIds: Collection<Long>,
        expenses: List<ExpenseEntry>,
        transfers: List<TransferEntry>,
    ): Report {
        val rows = ArrayList<Row>(expenses.size + transfers.size)

        for (expense in expenses) {
            val cells = mutableMapOf<Long, Cell>()
            for ((memberId, paid) in expense.payments) {
                merge(cells, memberId, paid = paid)
            }
            for ((memberId, owed) in expense.shares) {
                merge(cells, memberId, owed = owed)
            }
            rows += Row(
                kind = RowKind.EXPENSE,
                id = expense.id,
                title = expense.description.ifBlank { "Expense" },
                amountMinor = expense.amountMinor,
                payerIds = expense.payments.keys.toList(),
                dateEpochDay = expense.dateEpochDay,
                timeMinutesOfDay = expense.timeMinutesOfDay,
                createdAtMillis = expense.createdAtMillis,
                cells = cells,
            )
        }

        for (transfer in transfers) {
            val cells = mapOf(
                transfer.fromMemberId to Cell(paidMinor = transfer.amountMinor),
                transfer.toMemberId to Cell(owedMinor = transfer.amountMinor),
            )
            rows += Row(
                kind = RowKind.PAYMENT,
                id = transfer.id,
                title = "Payment",
                amountMinor = transfer.amountMinor,
                payerIds = listOf(transfer.fromMemberId),
                dateEpochDay = transfer.dateEpochDay,
                timeMinutesOfDay = null,
                createdAtMillis = transfer.createdAtMillis,
                cells = cells,
            )
        }

        rows.sortWith(
            compareBy<Row>(
                { it.dateEpochDay },
                { it.sortMinutes },
                { it.createdAtMillis },
                { it.kind.ordinal },
                { it.id },
            )
        )

        val net = memberIds.associateWith { 0L }.toMutableMap()
        for (row in rows) {
            for ((memberId, cell) in row.cells) {
                net.merge(memberId, cell.netMinor, Long::plus)
            }
        }
        return Report(rows, net)
    }

    private fun merge(
        cells: MutableMap<Long, Cell>,
        memberId: Long,
        paid: Long = 0L,
        owed: Long = 0L,
    ) {
        val current = cells[memberId] ?: Cell()
        cells[memberId] = Cell(
            paidMinor = current.paidMinor + paid,
            owedMinor = current.owedMinor + owed,
        )
    }

    private fun localMinutes(millis: Long): Int {
        val time = Instant.ofEpochMilli(millis)
            .atZone(ZoneId.systemDefault())
            .toLocalTime()
        return time.hour * 60 + time.minute
    }
}
