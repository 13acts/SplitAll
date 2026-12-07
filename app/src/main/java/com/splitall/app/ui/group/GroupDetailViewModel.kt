package com.splitall.app.ui.group

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.splitall.app.data.db.entity.GroupEntity
import com.splitall.app.data.db.entity.MemberEntity
import com.splitall.app.data.db.ExpenseWithDetails
import com.splitall.app.data.repository.ExpenseRepository
import com.splitall.app.data.repository.GroupRepository
import com.splitall.app.data.repository.toSplitSpec
import com.splitall.app.engine.SettlementCalculator
import com.splitall.app.engine.SplitCalculator
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class GroupDetailUiState(
    val loading: Boolean = true,
    val group: GroupEntity? = null,
    val members: List<MemberEntity> = emptyList(),
    val expenses: List<ExpenseWithDetails> = emptyList(),
    /** memberId -> paid - owed. Positive: is owed money. */
    val balances: Map<Long, Long> = emptyMap(),
    val settlements: List<SettlementCalculator.Settlement> = emptyList(),
    val totalSpentMinor: Long = 0L,
)

class GroupDetailViewModel(
    groupId: Long,
    groupRepository: GroupRepository,
    expenseRepository: ExpenseRepository,
) : ViewModel() {

    val uiState: StateFlow<GroupDetailUiState> = combine(
        groupRepository.observeGroup(groupId),
        groupRepository.observeMembers(groupId),
        expenseRepository.observeExpenses(groupId),
    ) { group, members, expenses ->
        val balances = computeBalances(members, expenses)
        GroupDetailUiState(
            loading = false,
            group = group,
            members = members,
            expenses = expenses,
            balances = balances,
            settlements = SettlementCalculator.computeSettlements(balances),
            totalSpentMinor = expenses.sumOf { it.expense.amountMinor },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), GroupDetailUiState())

    private fun computeBalances(
        members: List<MemberEntity>,
        expenses: List<ExpenseWithDetails>,
    ): Map<Long, Long> {
        val balances = members.associate { it.id to 0L }.toMutableMap()
        for (expenseWithDetails in expenses) {
            try {
                for (payment in expenseWithDetails.payments) {
                    balances.merge(payment.memberId, payment.amountMinor, Long::plus)
                }
                val owed = SplitCalculator.calculate(
                    expenseWithDetails.expense.amountMinor,
                    expenseWithDetails.toSplitSpec(),
                )
                for ((memberId, amount) in owed) {
                    balances.merge(memberId, -amount, Long::plus)
                }
            } catch (_: IllegalArgumentException) {
                // Corrupt/invalid expense — skip it rather than breaking the stream.
            }
        }
        return balances
    }
}
