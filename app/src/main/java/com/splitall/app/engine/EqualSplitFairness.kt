package com.splitall.app.engine

/**
 * Rotates the tie-breaking order of equal splits across expenses.
 *
 * Rounding an expense to whole cents must happen in minor units, but always
 * giving the extra cents to the first participants is unfair over time. The
 * previously rounded amounts tell us who received the larger share last time;
 * the next split starts just after that member. After repeated equal splits
 * with the same participants, the extra cents therefore cycle through everyone.
 */
object EqualSplitFairness {

    /**
     * One previous equal split, including the participant order used when its
     * rounding ties were resolved. History is ordered most recent first.
     */
    data class PastSplit(
        val participantIdsInRoundingOrder: List<Long>,
        val totalMinor: Long,
        val amounts: Map<Long, Long>,
    )

    /**
     * Returns [participantIds] rotated so the next extra cent goes to someone
     * after the last member who received a larger share in the previous uneven
     * split with the same participants. Even splits do not move the rotation.
     */
    fun nextParticipantOrder(
        participantIds: List<Long>,
        history: List<PastSplit>,
    ): List<Long> {
        if (participantIds.size < 2) return participantIds
        val participants = participantIds.toSet()
        val previous = history.firstOrNull { past ->
            past.participantIdsInRoundingOrder.size == participants.size &&
                past.participantIdsInRoundingOrder.toSet() == participants &&
                past.totalMinor % participants.size != 0L
        } ?: return participantIds

        val base = Math.floorDiv(previous.totalMinor, participants.size)
        val lastLargerShareId = previous.participantIdsInRoundingOrder.lastOrNull { id ->
            (previous.amounts[id] ?: return@lastOrNull false) > base
        } ?: return participantIds

        val lastIndex = participantIds.indexOf(lastLargerShareId)
        if (lastIndex < 0) return participantIds
        val start = (lastIndex + 1) % participantIds.size
        return participantIds.drop(start) + participantIds.take(start)
    }
}
