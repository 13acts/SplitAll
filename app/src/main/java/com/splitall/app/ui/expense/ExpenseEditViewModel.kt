package com.splitall.app.ui.expense

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.splitall.app.data.db.entity.ExpenseEntity
import com.splitall.app.data.db.entity.MemberEntity
import com.splitall.app.data.db.entity.PaymentEntity
import com.splitall.app.data.db.entity.ShareEntity
import com.splitall.app.data.model.ExpenseCategory
import com.splitall.app.data.model.SplitMethod
import com.splitall.app.data.repository.ExpenseRepository
import com.splitall.app.data.repository.GroupRepository
import com.splitall.app.data.repository.resolvedShares
import com.splitall.app.engine.AmountExpression
import com.splitall.app.engine.EqualSplitFairness
import com.splitall.app.engine.Money
import com.splitall.app.engine.SplitCalculator
import com.splitall.app.engine.SplitSpec
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.DecimalFormatSymbols
import java.time.LocalDate
import java.time.LocalTime

data class ExpenseEditUiState(
    val loading: Boolean = true,
    val isEdit: Boolean = false,
    val groupCurrency: String = "EUR",
    val description: String = "",
    val amountText: String = "",
    val dateEpochDay: Long = LocalDate.now().toEpochDay(),
    /** Local time of day in minutes (0..1439); null keeps the entry date-only. */
    val timeMinutesOfDay: Int? = LocalTime.now().let { it.hour * 60 + it.minute },
    val category: ExpenseCategory = ExpenseCategory.OTHER,
    val members: List<MemberEntity> = emptyList(),
    val singlePayerId: Long = 0L,
    val multiplePayers: Boolean = false,
    /** memberId -> amount text, only used in multiple-payers mode. */
    val payerAmounts: Map<Long, String> = emptyMap(),
    val participants: Set<Long> = emptySet(),
    val splitMethod: SplitMethod = SplitMethod.EQUAL,
    /** memberId -> per-method value text (exact amount / shares / percent). */
    val shareValues: Map<Long, String> = emptyMap(),
    /** Previous equal splits, most recent first, used to rotate rounding cents. */
    val roundingHistory: List<EqualSplitFairness.PastSplit> = emptyList(),
    /** Original stored order when editing; keeps an unchanged expense stable. */
    val roundingOrderOnOpen: List<Long>? = null,
    /** Last field filled automatically, so the UI can flash it. */
    val autoFilledShareId: Long? = null,
    /** Last payer field filled automatically, so the UI can flash it. */
    val autoFilledPayerId: Long? = null,
    /** Bumped every time an auto-fill happens; drives the flash animation. */
    val autoFillTick: Int = 0,
    val saved: Boolean = false,
    val deleted: Boolean = false,
) {
    /** Evaluates the amount field, which may hold a small arithmetic expression. */
    val amountMinor: Long?
        get() = AmountExpression.evaluateToMinor(amountText)

    /** True when the field contains an expression rather than a plain number. */
    val amountIsExpression: Boolean
        get() = amountText.any { it in "+-*/()" }

    /** Payer id -> paid amount in minor units; null when inputs are invalid. */
    val parsedPayers: Map<Long, Long>?
        get() {
            val amount = amountMinor ?: return null
            if (!multiplePayers) {
                return if (singlePayerId != 0L) mapOf(singlePayerId to amount) else null
            }
            val result = mutableMapOf<Long, Long>()
            for ((id, text) in payerAmounts) {
                val value = if (text.isBlank()) 0L else Money.parseToMinor(text) ?: return null
                if (value < 0) return null
                if (value > 0) result[id] = value
            }
            return if (result.isEmpty()) null else result
        }

    val payersValid: Boolean
        get() {
            val payers = parsedPayers ?: return false
            return payers.values.sum() == amountMinor
        }

    /** The engine spec for the current inputs; null while invalid. */
    val splitSpec: SplitSpec?
        get() {
            if (participants.isEmpty()) return null
            return when (splitMethod) {
                SplitMethod.EQUAL -> SplitSpec.Equal(participants.toList())

                SplitMethod.EXACT -> {
                    val amount = amountMinor ?: return null
                    val amounts = mutableMapOf<Long, Long>()
                    for (id in participants) {
                        val text = shareValues[id].orEmpty()
                        val value = if (text.isBlank()) 0L else Money.parseToMinor(text) ?: return null
                        amounts[id] = value
                    }
                    if (amounts.values.sum() != amount) null else SplitSpec.Exact(amounts)
                }

                SplitMethod.SHARES -> {
                    val weights = mutableMapOf<Long, Long>()
                    for (id in participants) {
                        val text = shareValues[id].orEmpty().ifBlank { "1" }
                        val value = text.toLongOrNull() ?: return null
                        if (value < 0) return null
                        weights[id] = value
                    }
                    if (weights.values.sum() <= 0) null else SplitSpec.Shares(weights)
                }

                SplitMethod.PERCENT -> {
                    val basisPoints = mutableMapOf<Long, Long>()
                    for (id in participants) {
                        val text = shareValues[id].orEmpty().ifBlank { "0" }
                        val value = Money.parsePercentToBp(text) ?: return null
                        if (value < 0) return null
                        basisPoints[id] = value
                    }
                    if (basisPoints.values.sum() != SplitSpec.TOTAL_BP) {
                        null
                    } else {
                        SplitSpec.Percent(basisPoints)
                    }
                }
            }
        }

    val canSave: Boolean
        get() = !loading && amountMinor != null && payersValid && splitSpec != null

    /** For the "remaining" hint in exact/multi-payer modes; null when inputs unparseable. */
    val payerRemainingMinor: Long?
        get() {
            if (!multiplePayers) return 0L
            val amount = amountMinor ?: return null
            var sum = 0L
            for ((_, text) in payerAmounts) {
                sum += if (text.isBlank()) 0L else Money.parseToMinor(text) ?: return null
            }
            return amount - sum
        }

    val exactRemainingMinor: Long?
        get() {
            if (splitMethod != SplitMethod.EXACT) return null
            val amount = amountMinor ?: return null
            var sum = 0L
            for (id in participants) {
                val text = shareValues[id].orEmpty()
                sum += if (text.isBlank()) 0L else Money.parseToMinor(text) ?: return null
            }
            return amount - sum
        }

    /** Sum of currently parsed percentages in basis points; null when unparseable. */
    val percentAllocatedBp: Long?
        get() {
            if (splitMethod != SplitMethod.PERCENT) return null
            var sum = 0L
            for (id in participants) {
                val text = shareValues[id].orEmpty().ifBlank { "0" }
                sum += Money.parsePercentToBp(text) ?: return null
            }
            return sum
        }

    /** Participant order used for an equal split, including fair rounding history. */
    fun equalParticipantOrder(participantIds: List<Long>): List<Long> {
        val original = roundingOrderOnOpen
        if (original != null &&
            original.size == participantIds.size &&
            original.toSet() == participantIds.toSet()
        ) {
            return original
        }
        return EqualSplitFairness.nextParticipantOrder(participantIds, roundingHistory)
    }

    /**
     * memberId -> money this member ends up paying for this expense, using the
     * same largest-remainder maths as a saved split. Shown under each field so
     * percentages and shares have a concrete amount next to them.
     */
    val previewAmounts: Map<Long, Long>
        get() {
            val amount = amountMinor ?: return emptyMap()
            if (participants.isEmpty()) return emptyMap()
            val ordered = members.map { it.id }.filter { it in participants }
            if (ordered.isEmpty()) return emptyMap()
            return when (splitMethod) {
                SplitMethod.EQUAL -> {
                    val fairOrder = equalParticipantOrder(ordered)
                    val shares = SplitCalculator.previewShares(amount, List(fairOrder.size) { 1L })
                    fairOrder.zip(shares).toMap()
                }

                SplitMethod.EXACT -> buildMap {
                    for (id in ordered) {
                        val text = shareValues[id].orEmpty()
                        if (text.isNotBlank()) put(id, Money.parseToMinor(text) ?: 0L)
                    }
                }

                SplitMethod.SHARES -> {
                    val weights = ordered.map { id ->
                        val text = shareValues[id].orEmpty().ifBlank { "1" }
                        text.toLongOrNull()?.coerceAtLeast(0L) ?: return emptyMap()
                    }
                    if (weights.sum() <= 0) return emptyMap()
                    ordered.zip(SplitCalculator.previewShares(amount, weights)).toMap()
                }

                SplitMethod.PERCENT -> {
                    val weights = ordered.map { id ->
                        val text = shareValues[id].orEmpty().ifBlank { "0" }
                        Money.parsePercentToBp(text) ?: return emptyMap()
                    }
                    if (weights.sum() <= 0) return emptyMap()
                    ordered.zip(SplitCalculator.previewShares(amount, weights)).toMap()
                }
            }
        }
}

class ExpenseEditViewModel(
    private val groupId: Long,
    private val expenseId: Long,
    private val groupRepository: GroupRepository,
    private val expenseRepository: ExpenseRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(ExpenseEditUiState())
    val state: StateFlow<ExpenseEditUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val group = groupRepository.getGroup(groupId)
            val members = groupRepository.getMembers(groupId)
            val roundingHistory = expenseRepository.getExpenses(groupId)
                .filter {
                    it.expense.id != expenseId && it.expense.splitMethod == SplitMethod.EQUAL
                }
                .mapNotNull { detail ->
                    val amounts = runCatching { detail.resolvedShares() }.getOrNull()
                        ?: return@mapNotNull null
                    EqualSplitFairness.PastSplit(
                        participantIdsInRoundingOrder = detail.shares.map { it.memberId },
                        totalMinor = detail.expense.amountMinor,
                        amounts = amounts,
                    )
                }
            val currency = group?.currency ?: "EUR"
            if (expenseId > 0L) {
                val details = expenseRepository.getExpenseWithDetails(expenseId)
                if (details == null) {
                    _state.update { it.copy(loading = false, members = members, groupCurrency = currency) }
                    return@launch
                }
                val expense = details.expense
                val multiplePayers = details.payments.size > 1
                val payerAmounts = details.payments.associate { it.memberId to Money.formatMinorForInput(it.amountMinor) }
                _state.update {
                    it.copy(
                        loading = false,
                        isEdit = true,
                        groupCurrency = currency,
                        members = members,
                        roundingHistory = roundingHistory,
                        roundingOrderOnOpen = details.shares.map { it.memberId },
                        description = expense.description,
                        amountText = Money.formatMinorForInput(expense.amountMinor),
                        dateEpochDay = expense.dateEpochDay,
                        timeMinutesOfDay = expense.timeMinutesOfDay,
                        category = expense.category,
                        splitMethod = expense.splitMethod,
                        singlePayerId = details.payments.firstOrNull()?.memberId ?: 0L,
                        multiplePayers = multiplePayers,
                        payerAmounts = if (multiplePayers) payerAmounts else emptyMap(),
                        participants = details.shares.map { s -> s.memberId }.toSet(),
                        shareValues = initialShareValues(expense.splitMethod, details.shares),
                    )
                }
            } else {
                _state.update {
                    it.copy(
                        loading = false,
                        isEdit = false,
                        groupCurrency = currency,
                        members = members,
                        roundingHistory = roundingHistory,
                        singlePayerId = members.firstOrNull()?.id ?: 0L,
                        participants = members.map { m -> m.id }.toSet(),
                    )
                }
            }
        }
    }

    private fun initialShareValues(
        method: SplitMethod,
        shares: List<ShareEntity>,
    ): Map<Long, String> = when (method) {
        SplitMethod.EXACT -> shares.associate { it.memberId to Money.formatMinorForInput(it.exactAmountMinor) }
        SplitMethod.SHARES -> shares.associate { it.memberId to it.weight.toString() }
        SplitMethod.PERCENT -> shares.associate { it.memberId to Money.formatPercentForInput(it.percentBp) }
        SplitMethod.EQUAL -> emptyMap()
    }

    fun setDescription(value: String) = _state.update { it.copy(description = value.take(80)) }

    fun setAmountText(value: String) = _state.update { current ->
        current
            .copy(amountText = value.filter { c -> c.isDigit() || c in ".,+-*/() " }.take(60))
            .withSplitAutoFill(editedId = null)
            .withPayerAutoFill(editedId = null)
    }

    /** Applies one keypad press to the amount field. */
    fun pressAmountKey(key: String) = _state.update { current ->
        current
            .copy(
                amountText = AmountExpression.appendKey(
                    current.amountText,
                    key,
                    decimalSeparator,
                ),
            )
            .withSplitAutoFill(editedId = null)
            .withPayerAutoFill(editedId = null)
    }

    fun backspaceAmount() = _state.update { current ->
        current
            .copy(amountText = current.amountText.dropLast(1))
            .withSplitAutoFill(editedId = null)
            .withPayerAutoFill(editedId = null)
    }

    fun clearAmount() = _state.update { current ->
        current
            .copy(amountText = "")
            .withSplitAutoFill(editedId = null)
            .withPayerAutoFill(editedId = null)
    }

    fun setDate(epochDay: Long) = _state.update { it.copy(dateEpochDay = epochDay) }

    /** Sets the time of day, or clears it when [minutes] is null (date-only entry). */
    fun setTime(minutes: Int?) = _state.update {
        it.copy(timeMinutesOfDay = minutes?.coerceIn(0, 1439))
    }

    fun setCategory(category: ExpenseCategory) = _state.update { it.copy(category = category) }

    fun setSinglePayer(memberId: Long) = _state.update { it.copy(singlePayerId = memberId) }

    fun toggleMultiplePayers(enabled: Boolean) = _state.update { current ->
        val next = if (enabled) {
            val amountText = current.amountMinor?.let { Money.formatMinorForInput(it) }
                ?: current.amountText
            current.copy(
                multiplePayers = true,
                payerAmounts = mapOf(current.singlePayerId to amountText),
            )
        } else {
            val bestPayer = current.parsedPayers?.maxByOrNull { entry -> entry.value }?.key
            current.copy(
                multiplePayers = false,
                singlePayerId = bestPayer ?: current.singlePayerId,
                payerAmounts = emptyMap(),
                autoFilledPayerId = null,
            )
        }
        next.withPayerAutoFill(editedId = null)
    }

    fun setPayerAmount(memberId: Long, value: String) = _state.update { current ->
        current
            .copy(
                payerAmounts = current.payerAmounts + (
                    memberId to value.filter { c -> c.isDigit() || c == '.' || c == ',' }.take(13)
                    ),
            )
            .withPayerAutoFill(editedId = memberId)
    }

    fun toggleParticipant(memberId: Long) = _state.update { current ->
        val next = if (memberId in current.participants) {
            current.participants - memberId
        } else {
            current.participants + memberId
        }
        current
            .copy(
                participants = next,
                shareValues = current.shareValues.toMutableMap().apply {
                    for (id in keys.toList()) {
                        if (id !in next) remove(id)
                    }
                },
            )
            .withSplitAutoFill(editedId = null)
    }

    fun selectAllParticipants() = _state.update { current ->
        current
            .copy(participants = current.members.map { m -> m.id }.toSet())
            .withSplitAutoFill(editedId = null)
    }

    fun selectNoParticipants() = _state.update {
        it.copy(participants = emptySet(), autoFilledShareId = null)
    }

    fun setSplitMethod(method: SplitMethod) = _state.update { current ->
        if (method == current.splitMethod) {
            current
        } else {
            current
                .copy(splitMethod = method, shareValues = defaultShareValues(method, current))
                .withSplitAutoFill(editedId = null)
        }
    }

    private fun defaultShareValues(
        method: SplitMethod,
        state: ExpenseEditUiState,
    ): Map<Long, String> = when (method) {
        SplitMethod.EQUAL -> emptyMap()
        SplitMethod.EXACT -> {
            val amount = state.amountMinor
            if (amount == null || state.participants.isEmpty()) {
                state.participants.associateWith { "" }
            } else {
                val fairOrder = state.equalParticipantOrder(state.participants.toList())
                val amounts = SplitCalculator.calculate(amount, SplitSpec.Equal(fairOrder))
                amounts.mapValues { (_, v) -> Money.formatMinorForInput(v) }
            }
        }

        SplitMethod.SHARES -> state.participants.associateWith { "1" }

        SplitMethod.PERCENT -> {
            val n = state.participants.size
            if (n == 0) {
                emptyMap()
            } else {
                val base = 100L / n
                var remainder = 100L % n
                state.participants.toList().associateWith { memberId ->
                    if (remainder > 0) {
                        remainder -= 1
                        (base + 1).toString()
                    } else {
                        base.toString()
                    }
                }
            }
        }
    }

    fun setShareValue(memberId: Long, value: String) = _state.update { current ->
        val filtered = when (current.splitMethod) {
            SplitMethod.SHARES -> value.filter { c -> c.isDigit() }.take(5)
            else -> value.filter { c -> c.isDigit() || c == '.' || c == ',' }.take(13)
        }
        current
            .copy(shareValues = current.shareValues + (memberId to filtered))
            .withSplitAutoFill(editedId = memberId)
    }

    fun save() {
        val current = _state.value
        if (!current.canSave) return
        viewModelScope.launch {
            val amount = current.amountMinor ?: return@launch
            val payers = current.parsedPayers ?: return@launch
            val spec = current.splitSpec ?: return@launch
            val shareParticipantOrder = if (spec is SplitSpec.Equal) {
                current.equalParticipantOrder(spec.participantIds)
            } else {
                spec.participantIds
            }
            val splitForSave = if (spec is SplitSpec.Equal) {
                SplitSpec.Equal(shareParticipantOrder)
            } else {
                spec
            }
            val calculatedShares = try {
                // Engine double-check; the UI should already guarantee this.
                SplitCalculator.calculate(amount, splitForSave)
            } catch (_: IllegalArgumentException) {
                return@launch
            }
            val id = if (current.isEdit) expenseId else 0L
            val expense = ExpenseEntity(
                id = id,
                groupId = groupId,
                description = current.description.trim(),
                amountMinor = amount,
                splitMethod = current.splitMethod,
                category = current.category,
                dateEpochDay = current.dateEpochDay,
                timeMinutesOfDay = current.timeMinutesOfDay,
            )
            val payments = payers.map { (memberId, paid) ->
                PaymentEntity(expenseId = id, memberId = memberId, amountMinor = paid)
            }
            val shares = shareParticipantOrder.map { memberId ->
                ShareEntity(
                    expenseId = id,
                    memberId = memberId,
                    weight = current.shareValues[memberId]?.toLongOrNull() ?: 1L,
                    // Persist the rounded result as well, so the member who got
                    // the extra cent is remembered by the next equal split.
                    exactAmountMinor = calculatedShares[memberId] ?: 0L,
                    percentBp = Money.parsePercentToBp(current.shareValues[memberId].orEmpty()) ?: 0L,
                )
            }
            expenseRepository.saveExpense(expense, payments, shares)
            _state.update { it.copy(saved = true) }
        }
    }

    fun delete() {
        if (!state.value.isEdit) return
        viewModelScope.launch {
            expenseRepository.deleteExpense(expenseId)
            _state.update { it.copy(deleted = true) }
        }
    }

    companion object {
        /** Locale decimal separator shown on the keypad; the parser accepts both , and . */
        private val decimalSeparator: Char = DecimalFormatSymbols.getInstance().decimalSeparator
    }
}
