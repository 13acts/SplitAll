package com.splitall.app

import com.splitall.app.engine.EqualSplitFairness
import com.splitall.app.engine.SplitCalculator
import com.splitall.app.engine.SplitSpec
import org.junit.Assert.assertEquals
import org.junit.Test

class EqualSplitFairnessTest {

    private val ids = listOf(1L, 2L, 3L)

    private fun split(
        totalMinor: Long,
        history: List<EqualSplitFairness.PastSplit>,
    ): Pair<List<Long>, Map<Long, Long>> {
        val order = EqualSplitFairness.nextParticipantOrder(ids, history)
        return order to SplitCalculator.calculate(totalMinor, SplitSpec.Equal(order))
    }

    @Test
    fun `repeated 5 euro splits rotate the extra cents fairly`() {
        var history = emptyList<EqualSplitFairness.PastSplit>()
        val totals = ids.associateWith { 0L }.toMutableMap()

        repeat(3) {
            val (order, amounts) = split(500L, history)
            assertEquals(500L, amounts.values.sum())
            amounts.forEach { (id, amount) -> totals[id] = totals.getValue(id) + amount }
            history = listOf(EqualSplitFairness.PastSplit(order, 500L, amounts)) + history
        }

        // 1.67 / 1.67 / 1.66, then 1.67 / 1.66 / 1.67,
        // then 1.66 / 1.67 / 1.67: nobody absorbs all the lost cents.
        assertEquals(mapOf(1L to 500L, 2L to 500L, 3L to 500L), totals)
    }

    @Test
    fun `an even split does not reset the rotation`() {
        val (firstOrder, firstAmounts) = split(400L, emptyList())
        val first = EqualSplitFairness.PastSplit(firstOrder, 400L, firstAmounts)

        val (evenOrder, evenAmounts) = split(300L, listOf(first))
        val even = EqualSplitFairness.PastSplit(evenOrder, 300L, evenAmounts)

        val (_, nextAmounts) = split(400L, listOf(even, first))
        assertEquals(134L, nextAmounts.getValue(2L))
        assertEquals(133L, nextAmounts.getValue(1L))
        assertEquals(133L, nextAmounts.getValue(3L))
    }

    @Test
    fun `history with different participants does not affect the order`() {
        val other = EqualSplitFairness.PastSplit(
            participantIdsInRoundingOrder = listOf(1L, 2L),
            totalMinor = 101L,
            amounts = mapOf(1L to 51L, 2L to 50L),
        )
        assertEquals(ids, EqualSplitFairness.nextParticipantOrder(ids, listOf(other)))
    }
}
