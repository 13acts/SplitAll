package com.splitall.app

import com.splitall.app.engine.ExpenseEntry
import com.splitall.app.engine.ReportBuilder
import com.splitall.app.engine.TransferEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReportBuilderTest {

    private val members = listOf(1L, 2L, 3L)

    private fun dinner(
        id: Long = 1L,
        date: Long = 100L,
        timeMinutesOfDay: Int? = 20 * 60,
        createdAtMillis: Long = 1_000L,
    ) = ExpenseEntry(
        id = id,
        description = "Dinner",
        dateEpochDay = date,
        amountMinor = 3000L,
        payments = mapOf(1L to 3000L),
        shares = mapOf(1L to 1000L, 2L to 1000L, 3L to 1000L),
        timeMinutesOfDay = timeMinutesOfDay,
        createdAtMillis = createdAtMillis,
    )

    private fun transfer(
        id: Long = 9L,
        date: Long = 100L,
        createdAtMillis: Long = 2_000L,
    ) = TransferEntry(
        id = id,
        fromMemberId = 2L,
        toMemberId = 1L,
        amountMinor = 1000L,
        dateEpochDay = date,
        note = "",
        createdAtMillis = createdAtMillis,
    )

    @Test
    fun `expense row splits payments and shares`() {
        val report = ReportBuilder.build(members, listOf(dinner()), emptyList())

        assertEquals(1, report.rows.size)
        val row = report.rows.single()
        assertEquals(ReportBuilder.RowKind.EXPENSE, row.kind)
        assertEquals("Dinner", row.title)
        assertEquals(3000L, row.amountMinor)
        assertEquals(3000L, row.cells.getValue(1L).paidMinor)
        assertEquals(1000L, row.cells.getValue(1L).owedMinor)
        assertEquals(0L, row.cells.getValue(2L).paidMinor)
        assertEquals(1000L, row.cells.getValue(2L).owedMinor)
        assertEquals(2000L, row.cells.getValue(1L).netMinor)
    }

    @Test
    fun `payment row credits the sender and debits the receiver`() {
        val report = ReportBuilder.build(members, emptyList(), listOf(transfer()))

        val row = report.rows.single()
        assertEquals(ReportBuilder.RowKind.PAYMENT, row.kind)
        assertEquals("Payment", row.title)
        assertEquals(listOf(2L), row.payerIds)
        assertEquals(1000L, row.cells.getValue(2L).paidMinor)
        assertEquals(1000L, row.cells.getValue(1L).owedMinor)
        assertNull(row.timeMinutesOfDay)
    }

    @Test
    fun `net balances include expenses and payments`() {
        val report = ReportBuilder.build(members, listOf(dinner()), listOf(transfer()))

        assertEquals(1000L, report.netByMember.getValue(1L))
        assertEquals(0L, report.netByMember.getValue(2L))
        assertEquals(-1000L, report.netByMember.getValue(3L))
        assertEquals(0L, report.netByMember.values.sum())
    }

    @Test
    fun `rows are ordered by date then time`() {
        val late = dinner(id = 1L, date = 100L, timeMinutesOfDay = 20 * 60)
        val early = dinner(id = 2L, date = 100L, timeMinutesOfDay = 9 * 60)
        val nextDay = dinner(id = 3L, date = 101L, timeMinutesOfDay = 8 * 60)

        val report = ReportBuilder.build(members, listOf(late, nextDay, early), emptyList())

        assertEquals(listOf(2L, 1L, 3L), report.rows.map { it.id })
    }

    @Test
    fun `payments and expenses interleave chronologically`() {
        val expenseNextDay = dinner(id = 1L, date = 101L)
        val paymentSameDay = transfer(id = 9L, date = 100L)

        val report = ReportBuilder.build(members, listOf(expenseNextDay), listOf(paymentSameDay))

        assertEquals(listOf(9L, 1L), report.rows.map { it.id })
    }

    @Test
    fun `entries without a time fall back to their creation time`() {
        val morning = dinner(id = 1L, date = 100L, timeMinutesOfDay = null, createdAtMillis = 1_000L)
        val evening = dinner(id = 2L, date = 100L, timeMinutesOfDay = null, createdAtMillis = 2_000L)

        val report = ReportBuilder.build(members, listOf(evening, morning), emptyList())

        assertEquals(listOf(1L, 2L), report.rows.map { it.id })
        assertTrue(report.rows[0].sortMinutes <= report.rows[1].sortMinutes)
    }

    @Test
    fun `empty group produces an empty report`() {
        val report = ReportBuilder.build(members, emptyList(), emptyList())

        assertTrue(report.rows.isEmpty())
        assertEquals(members.associateWith { 0L }, report.netByMember)
    }
}
