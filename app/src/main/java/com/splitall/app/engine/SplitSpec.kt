package com.splitall.app.engine

/**
 * How the total of an expense is divided between participants.
 * Pure data, no Android dependencies — unit-testable on the JVM.
 */
sealed interface SplitSpec {
    val participantIds: List<Long>

    data class Equal(override val participantIds: List<Long>) : SplitSpec

    data class Exact(val amounts: Map<Long, Long>) : SplitSpec {
        override val participantIds: List<Long> = amounts.keys.toList()
    }

    data class Shares(val weights: Map<Long, Long>) : SplitSpec {
        override val participantIds: List<Long> = weights.keys.toList()
    }

    /** Percentages in basis points: 100% = [TOTAL_BP]. */
    data class Percent(val basisPoints: Map<Long, Long>) : SplitSpec {
        override val participantIds: List<Long> = basisPoints.keys.toList()
    }

    companion object {
        const val TOTAL_BP: Long = 10_000L
    }
}
