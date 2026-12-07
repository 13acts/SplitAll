package com.splitall.app.ui.group

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.splitall.app.data.db.ExpenseWithDetails
import com.splitall.app.data.db.entity.GroupEntity
import com.splitall.app.data.db.entity.MemberEntity
import com.splitall.app.data.db.entity.TransferEntity
import com.splitall.app.data.repository.ExpenseRepository
import com.splitall.app.data.repository.GroupRepository
import com.splitall.app.data.repository.TransferRepository
import com.splitall.app.data.repository.toExpenseEntry
import com.splitall.app.data.repository.toTransferEntry
import com.splitall.app.engine.ExpenseEntry
import com.splitall.app.engine.ReportBuilder
import com.splitall.app.engine.SettlementCalculator
import com.splitall.app.engine.SummaryCalculator
import com.splitall.app.engine.TransferEntry
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class GroupDetailUiState(
    val loading: Boolean = true,
    val group: GroupEntity? = null,
    val members: List<MemberEntity> = emptyList(),
    val expenses: List<ExpenseWithDetails> = emptyList(),
    val transfers: List<TransferEntry> = emptyList(),
    /** memberId -> paid - owed, including settled transfers. Positive: is owed money. */
    val balances: Map<Long, Long> = emptyMap(),
    val settlements: List<SettlementCalculator.Settlement> = emptyList(),
    /** Per-expense shares, computed once so the row details stay cheap. */
    val sharesByExpense: Map<Long, Map<Long, Long>> = emptyMap(),
    val summary: SummaryCalculator.Summary = SummaryCalculator.Summary.empty(),
    val totalSpentMinor: Long = 0L,
    val totalPaidMinor: Long = 0L,
    val totalTransferredMinor: Long = 0L,
    /** Chronological matrix of expenses and payments, one row per entry. */
    val report: ReportBuilder.Report = ReportBuilder.Report.empty(),
) {
    val currency: String get() = group?.currency ?: "EUR"
}

class GroupDetailViewModel(
    private val groupId: Long,
    groupRepository: GroupRepository,
    private val expenseRepository: ExpenseRepository,
    private val transferRepository: TransferRepository,
) : ViewModel() {

    private val lastSettledIds = MutableStateFlow<List<Long>>(emptyList())

    private val _settledEvents = MutableSharedFlow<List<Long>>(extraBufferCapacity = 4)
    /** Emits the ids of the transfers just recorded, so the screen can offer Undo. */
    val settledEvents: SharedFlow<List<Long>> = _settledEvents.asSharedFlow()

    val uiState: StateFlow<GroupDetailUiState> = combine(
        groupRepository.observeGroup(groupId),
        groupRepository.observeMembers(groupId),
        expenseRepository.observeExpenses(groupId),
        transferRepository.observeTransfers(groupId),
        lastSettledIds,
    ) { group, members, expenses, transfers, _ ->
        val entries: List<ExpenseEntry> = expenses.mapNotNull { it.toExpenseEntry() }
        val transferEntries: List<TransferEntry> = transfers.map { it.toTransferEntry() }
        val summary = SummaryCalculator.compute(members.map { it.id }, entries, transferEntries)
        val balances = summary.memberLines.associate { it.memberId to it.netMinor }
        GroupDetailUiState(
            loading = false,
            group = group,
            members = members,
            expenses = expenses,
            transfers = transferEntries,
            balances = balances,
            settlements = SettlementCalculator.computeSettlements(balances),
            sharesByExpense = entries.associate { it.id to it.shares },
            summary = summary,
            totalSpentMinor = summary.totalSpentMinor,
            totalPaidMinor = entries.sumOf { it.amountMinor },
            totalTransferredMinor = transferEntries.sumOf { it.amountMinor },
            report = ReportBuilder.build(members.map { it.id }, entries, transferEntries),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), GroupDetailUiState())

    /** Records a transfer for one suggested settlement, dated today. */
    fun settle(settlement: SettlementCalculator.Settlement) {
        viewModelScope.launch {
            val id = transferRepository.addTransfer(
                groupId = groupId,
                fromMemberId = settlement.fromMemberId,
                toMemberId = settlement.toMemberId,
                amountMinor = settlement.amountMinor,
                dateEpochDay = LocalDate.now().toEpochDay(),
                note = SETTLEMENT_NOTE,
            )
            lastSettledIds.value = listOf(id)
            _settledEvents.emit(listOf(id))
        }
    }

    /** Records every suggested settlement at once. */
    fun settleAll() {
        val settlements = uiState.value.settlements
        if (settlements.isEmpty()) return
        viewModelScope.launch {
            val today = LocalDate.now().toEpochDay()
            val ids = transferRepository.addTransfers(
                settlements.map { settlement ->
                    TransferEntity(
                        groupId = groupId,
                        fromMemberId = settlement.fromMemberId,
                        toMemberId = settlement.toMemberId,
                        amountMinor = settlement.amountMinor,
                        dateEpochDay = today,
                        note = SETTLEMENT_NOTE,
                    )
                }
            )
            lastSettledIds.value = ids
            _settledEvents.emit(ids)
        }
    }

    /** Removes the transfers created by a settle action (snackbar Undo). */
    fun undoSettlements(ids: List<Long>) {
        if (ids.isEmpty()) return
        viewModelScope.launch {
            transferRepository.deleteTransfers(ids)
            if (lastSettledIds.value == ids) lastSettledIds.value = emptyList()
        }
    }

    /** Free-form member-to-member payment, not tied to an expense. */
    fun recordTransfer(fromMemberId: Long, toMemberId: Long, amountMinor: Long, note: String) {
        if (fromMemberId == toMemberId || amountMinor <= 0) return
        viewModelScope.launch {
            transferRepository.addTransfer(
                groupId = groupId,
                fromMemberId = fromMemberId,
                toMemberId = toMemberId,
                amountMinor = amountMinor,
                dateEpochDay = LocalDate.now().toEpochDay(),
                note = note.trim(),
            )
        }
    }

    fun deleteTransfer(transferId: Long) {
        viewModelScope.launch { transferRepository.deleteTransfer(transferId) }
    }

    fun deleteExpense(expenseId: Long) {
        viewModelScope.launch { expenseRepository.deleteExpense(expenseId) }
    }

    companion object {
        const val SETTLEMENT_NOTE = "Settlement"
    }
}
