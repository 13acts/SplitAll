package com.splitall.app.data.repository

import com.splitall.app.data.db.ExpenseWithDetails
import com.splitall.app.data.model.SplitMethod
import com.splitall.app.engine.SplitSpec

/** Maps database rows into pure engine specs. */
fun ExpenseWithDetails.toSplitSpec(): SplitSpec = when (expense.splitMethod) {
    SplitMethod.EQUAL -> SplitSpec.Equal(shares.map { it.memberId })
    SplitMethod.EXACT -> SplitSpec.Exact(shares.associate { it.memberId to it.exactAmountMinor })
    SplitMethod.SHARES -> SplitSpec.Shares(shares.associate { it.memberId to it.weight })
    SplitMethod.PERCENT -> SplitSpec.Percent(shares.associate { it.memberId to it.percentBp })
}
