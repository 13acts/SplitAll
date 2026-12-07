package com.splitall.app.ui.expense

import com.splitall.app.data.model.SplitMethod
import com.splitall.app.engine.Money
import com.splitall.app.engine.SplitSpec

/**
 * Auto-fills the last field of a split so the parts add up to the total.
 *
 * Kept as pure functions on the UI state so the rules can be unit-tested
 * without a ViewModel. Returns the same state when nothing should change.
 */
internal fun ExpenseEditUiState.withSplitAutoFill(editedId: Long?): ExpenseEditUiState {
    if (splitMethod != SplitMethod.EXACT && splitMethod != SplitMethod.PERCENT) return this
    if (participants.size < 2) return this
    val ordered = members.map { it.id }.filter { it in participants }
    val last = ordered.lastOrNull() ?: return this
    if (last == editedId) return copy(autoFilledShareId = null)
    val amount = amountMinor ?: return this
    val others = ordered.dropLast(1)

    val remainder = when (splitMethod) {
        SplitMethod.EXACT -> {
            var sum = 0L
            for (id in others) {
                val text = shareValues[id].orEmpty()
                if (text.isNotBlank()) sum += Money.parseToMinor(text) ?: return this
            }
            amount - sum
        }

        SplitMethod.PERCENT -> {
            var sum = 0L
            for (id in others) {
                val text = shareValues[id].orEmpty()
                if (text.isNotBlank()) sum += Money.parsePercentToBp(text) ?: return this
            }
            SplitSpec.TOTAL_BP - sum
        }

        else -> return this
    }

    val valid = when (splitMethod) {
        SplitMethod.EXACT -> remainder > 0
        else -> remainder >= 0
    }
    if (!valid) return this

    val formatted = when (splitMethod) {
        SplitMethod.EXACT -> Money.formatMinorForInput(remainder)
        else -> Money.formatPercentForInput(remainder)
    }
    // Only flash when the value really changed, not on every keystroke elsewhere.
    if (autoFilledShareId == last && shareValues[last] == formatted) return this
    return copy(
        shareValues = shareValues + (last to formatted),
        autoFilledShareId = last,
        autoFillTick = autoFillTick + 1,
    )
}

/** Same idea for the multiple-payers fields: the last payer gets the remainder. */
internal fun ExpenseEditUiState.withPayerAutoFill(editedId: Long?): ExpenseEditUiState {
    if (!multiplePayers) return this
    if (members.size < 2) return this
    val last = members.last().id
    if (last == editedId) return copy(autoFilledPayerId = null)
    val amount = amountMinor ?: return this

    var sum = 0L
    for ((id, text) in payerAmounts) {
        if (id == last) continue
        if (text.isNotBlank()) sum += Money.parseToMinor(text) ?: return this
    }
    val remainder = amount - sum
    if (remainder <= 0) return this

    val formatted = Money.formatMinorForInput(remainder)
    if (autoFilledPayerId == last && payerAmounts[last] == formatted) return this
    return copy(
        payerAmounts = payerAmounts + (last to formatted),
        autoFilledPayerId = last,
        autoFillTick = autoFillTick + 1,
    )
}
