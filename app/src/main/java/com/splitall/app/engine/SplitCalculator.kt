package com.splitall.app.engine

/**
 * Splits an expense total between participants according to a [SplitSpec].
 *
 * Every returned split sums exactly to the expense total — remainders are
 * distributed deterministically (largest fractional part first, ties broken
 * by participant order) so no cent is ever lost.
 */
object SplitCalculator {

    fun calculate(totalMinor: Long, spec: SplitSpec): Map<Long, Long> {
        require(totalMinor > 0) { "total must be positive" }
        return when (spec) {
            is SplitSpec.Equal -> {
                require(spec.participantIds.isNotEmpty()) { "need at least one participant" }
                val amounts = distributeByWeights(totalMinor, List(spec.participantIds.size) { 1L })
                spec.participantIds.zip(amounts).toMap()
            }

            is SplitSpec.Exact -> {
                require(spec.amounts.values.all { it >= 0 }) { "amounts must not be negative" }
                val sum = spec.amounts.values.sum()
                require(sum == totalMinor) {
                    "exact amounts sum to $sum but total is $totalMinor"
                }
                spec.amounts
            }

            is SplitSpec.Shares -> {
                require(spec.weights.values.all { it >= 0 }) { "weights must not be negative" }
                val weightSum = spec.weights.values.sum()
                require(weightSum > 0) { "weights must sum to something positive" }
                val amounts = distributeByWeights(totalMinor, spec.weights.values.toList())
                spec.weights.keys.toList().zip(amounts).toMap()
            }

            is SplitSpec.Percent -> {
                require(spec.basisPoints.values.all { it >= 0 }) { "percents must not be negative" }
                val bpSum = spec.basisPoints.values.sum()
                require(bpSum == SplitSpec.TOTAL_BP) {
                    "percent basis points sum to $bpSum but must be ${SplitSpec.TOTAL_BP}"
                }
                val amounts = distributeByWeights(totalMinor, spec.basisPoints.values.toList())
                spec.basisPoints.keys.toList().zip(amounts).toMap()
            }
        }
    }

    /**
     * Public preview of a weighted split, used by the editor to show the
     * resulting amount under each field. Same maths as a real split, so the
     * preview always matches what gets saved.
     */
    fun previewShares(totalMinor: Long, weights: List<Long>): List<Long> {
        require(totalMinor > 0) { "total must be positive" }
        require(weights.isNotEmpty()) { "need at least one weight" }
        require(weights.all { it >= 0 }) { "weights must not be negative" }
        require(weights.sum() > 0) { "weights must sum to something positive" }
        return distributeByWeights(totalMinor, weights)
    }

    /**
     * Distributes [totalMinor] proportionally to [weights] using the largest
     * remainder method. Returns amounts in the order of [weights]; the sum of
     * the result is always exactly [totalMinor].
     */
    internal fun distributeByWeights(totalMinor: Long, weights: List<Long>): List<Long> {
        val weightSum = weights.sum()
        require(weightSum > 0) { "weights must sum to something positive" }
        val bases = weights.map { w -> Math.floorDiv(totalMinor * w, weightSum) }
        val remainders = weights.mapIndexed { i, w ->
            val product = totalMinor * w
            Math.floorMod(product, weightSum) to i
        }
        val leftover = totalMinor - bases.sum()
        val winners = remainders
            .sortedWith(
                compareByDescending<Pair<Long, Int>> { it.first }.thenBy { it.second }
            )
            .take(leftover.toInt())
            .map { it.second }
            .toSet()
        return bases.mapIndexed { i, base -> if (i in winners) base + 1 else base }
    }
}
