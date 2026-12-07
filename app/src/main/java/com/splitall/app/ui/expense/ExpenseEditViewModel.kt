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
import com.splitall.app.engine.Money
import com.splitall.app.engine.SplitCalculator
import com.splitall.app.engine.SplitSpec
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

data class ExpenseEditUiState(
    val loading: Boolean = true,
    val isEdit: Boolean = false,
    val groupCurrency: String = "EUR",
    val description: String = "",
    val amountText: String = "",
    val dateEpochDay: Long = LocalDate.now().toEpochDay(),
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
    val saved: Boolean = false,
    val deleted: Boolean = false,
) {
    val amountMinor: Long?
        get() = Money.parseToMinor(amountText)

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
                        val value = parsePercentToBp(text) ?: return null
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
                sum += parsePercentToBp(text) ?: return null
            }
            return sum
        }
}

/** Parses "33.5" / "33,5" / "34" into basis points (3350 / 3400). */
private fun parsePercentToBp(text: String): Long? {
    val t = text.trim().replace(" ", "")
    if (t.isEmpty()) return null
    val idx = maxOf(t.lastIndexOf(','), t.lastIndexOf('.'))
    val intPart: String
    val fracPart: String
    if (idx == -1) {
        intPart = t
        fracPart = ""
    } else {
        intPart = t.substring(0, idx)
        fracPart = t.substring(idx + 1)
    }
    if (intPart.isEmpty() && fracPart.isEmpty()) return null
    if (intPart.any { !it.isDigit() } || fracPart.any { !it.isDigit() }) return null
    if (fracPart.length > 2) return null
    val whole = if (intPart.isEmpty()) 0L else intPart.toLongOrNull() ?: return null
    if (whole > 10_000L) return null
    val frac = if (fracPart.isEmpty()) 0L else fracPart.padEnd(2, '0').toLong()
    return whole * 100 + frac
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
            val currency = group?.currency ?: "EUR"
            if (expenseId > 0L) {
                val details = expenseRepository.getExpenseWithDetails(expenseId)
                if (details == null) {
                    _state.update { it.copy(loading = false, members = members, groupCurrency = currency) }
                    return@launch
                }
                val expense = details.expense
                val multiplePayers = details.payments.size > 1
                val payerAmounts = details.payments.associate { it.memberId to Money.formatPlainMinor(it.amountMinor) }
                _state.update {
                    it.copy(
                        loading = false,
                        isEdit = true,
                        groupCurrency = currency,
                        members = members,
                        description = expense.description,
                        amountText = Money.formatPlainMinor(expense.amountMinor),
                        dateEpochDay = expense.dateEpochDay,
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
        SplitMethod.EXACT -> shares.associate { it.memberId to Money.formatPlainMinor(it.exactAmountMinor) }
        SplitMethod.SHARES -> shares.associate { it.memberId to it.weight.toString() }
        SplitMethod.PERCENT -> shares.associate { it.memberId to Money.formatPercent(it.percentBp) }
        SplitMethod.EQUAL -> emptyMap()
    }

    fun setDescription(value: String) = _state.update { it.copy(description = value.take(80)) }

    fun setAmountText(value: String) = _state.update {
        it.copy(amountText = value.filter { c -> c.isDigit() || c == '.' || c == ',' }.take(13))
    }

    fun setDate(epochDay: Long) = _state.update { it.copy(dateEpochDay = epochDay) }

    fun setCategory(category: ExpenseCategory) = _state.update { it.copy(category = category) }

    fun setSinglePayer(memberId: Long) = _state.update { it.copy(singlePayerId = memberId) }

    fun toggleMultiplePayers(enabled: Boolean) = _state.update {
        if (enabled) {
            it.copy(
                multiplePayers = true,
                payerAmounts = mapOf(it.singlePayerId to it.amountText),
            )
        } else {
            val bestPayer = it.parsedPayers?.maxByOrNull { entry -> entry.value }?.key
            it.copy(
                multiplePayers = false,
                singlePayerId = bestPayer ?: it.singlePayerId,
                payerAmounts = emptyMap(),
            )
        }
    }

    fun setPayerAmount(memberId: Long, value: String) = _state.update {
        it.copy(
            payerAmounts = it.payerAmounts + (memberId to value.filter { c -> c.isDigit() || c == '.' || c == ',' }.take(13)),
        )
    }

    fun toggleParticipant(memberId: Long) = _state.update {
        val next = if (memberId in it.participants) {
            it.participants - memberId
        } else {
            it.participants + memberId
        }
        it.copy(
            participants = next,
            shareValues = it.shareValues.toMutableMap().apply {
                for (id in keys.toList()) {
                    if (id !in next) remove(id)
                }
            },
        )
    }

    fun selectAllParticipants() = _state.update {
        it.copy(participants = it.members.map { m -> m.id }.toSet())
    }

    fun selectNoParticipants() = _state.update { it.copy(participants = emptySet()) }

    fun setSplitMethod(method: SplitMethod) = _state.update {
        if (method == it.splitMethod) it else it.copy(splitMethod = method, shareValues = defaultShareValues(method, it))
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
                val amounts = SplitCalculator.calculate(
                    amount,
                    SplitSpec.Equal(state.participants.toList()),
                )
                amounts.mapValues { (_, v) -> Money.formatPlainMinor(v) }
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

    fun setShareValue(memberId: Long, value: String) = _state.update {
        val filtered = when (it.splitMethod) {
            SplitMethod.SHARES -> value.filter { c -> c.isDigit() }.take(5)
            else -> value.filter { c -> c.isDigit() || c == '.' || c == ',' }.take(13)
        }
        it.copy(shareValues = it.shareValues + (memberId to filtered))
    }

    fun save() {
        val current = _state.value
        if (!current.canSave) return
        viewModelScope.launch {
            val amount = current.amountMinor ?: return@launch
            val payers = current.parsedPayers ?: return@launch
            val spec = current.splitSpec ?: return@launch
            // Engine double-check; the UI should already guarantee this.
            try {
                SplitCalculator.calculate(amount, spec)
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
            )
            val payments = payers.map { (memberId, paid) ->
                PaymentEntity(expenseId = id, memberId = memberId, amountMinor = paid)
            }
            val shares = current.participants.map { memberId ->
                ShareEntity(
                    expenseId = id,
                    memberId = memberId,
                    weight = current.shareValues[memberId]?.toLongOrNull() ?: 1L,
                    exactAmountMinor = Money.parseToMinor(current.shareValues[memberId].orEmpty()) ?: 0L,
                    percentBp = parsePercentToBp(current.shareValues[memberId].orEmpty()) ?: 0L,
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
}
