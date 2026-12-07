package com.splitall.app.ui.group

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.splitall.app.R
import com.splitall.app.SplitAllApp
import com.splitall.app.data.db.ExpenseWithDetails
import com.splitall.app.data.db.entity.MemberEntity
import com.splitall.app.engine.Money
import com.splitall.app.engine.ReportBuilder
import com.splitall.app.engine.SettlementCalculator
import com.splitall.app.engine.TransferEntry
import com.splitall.app.ui.ViewModelFactory
import com.splitall.app.ui.components.MemberAvatar
import com.splitall.app.ui.components.SwipeRevealRow
import com.splitall.app.ui.components.icon
import com.splitall.app.ui.theme.GoldAccent
import com.splitall.app.ui.theme.GoldAccentDark
import com.splitall.app.ui.theme.NegativeRed
import com.splitall.app.ui.theme.NegativeRedDark
import com.splitall.app.ui.theme.PositiveGreen
import com.splitall.app.ui.theme.PositiveGreenDark
import com.splitall.app.ui.theme.ZebraDark
import com.splitall.app.ui.theme.ZebraLight
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val DATE_FORMAT: DateTimeFormatter =
    DateTimeFormatter.ofPattern("d MMM yyyy")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupDetailScreen(
    groupId: Long,
    onEditGroup: () -> Unit,
    onAddExpense: () -> Unit,
    onEditExpense: (Long) -> Unit,
    onOpenMembers: () -> Unit,
    onBack: () -> Unit,
) {
    val app = LocalContext.current.applicationContext as SplitAllApp
    val context = LocalContext.current
    val viewModel: GroupDetailViewModel = viewModel(
        key = "groupDetail_$groupId",
        factory = ViewModelFactory {
            GroupDetailViewModel(
                groupId = groupId,
                groupRepository = app.container.groupRepository,
                expenseRepository = app.container.expenseRepository,
                transferRepository = app.container.transferRepository,
            )
        },
    )
    val state by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val exportFailedMessage = stringResource(R.string.export_failed)

    var selectedTab by remember { mutableIntStateOf(0) }
    var pendingDeleteExpenseId by remember { mutableStateOf<Long?>(null) }
    var pendingDeleteTransferId by remember { mutableStateOf<Long?>(null) }
    var showRecordTransfer by remember { mutableStateOf(false) }

    // Settle actions report back how many transfers were written, so the
    // snackbar can offer Undo without waiting for the database round-trip.
    LaunchedEffect(viewModel) {
        viewModel.settledEvents.collect { ids ->
            val result = snackbarHostState.showSnackbar(
                message = context.resources.getQuantityString(
                    R.plurals.settlement_recorded,
                    ids.size,
                    ids.size,
                ),
                actionLabel = context.getString(R.string.action_undo),
                duration = SnackbarDuration.Long,
            )
            if (result == SnackbarResult.ActionPerformed) {
                viewModel.undoSettlements(ids)
            }
        }
    }

    val exportPdf: () -> Unit = {
        scope.launch {
            val file = app.container.exportRepository.exportGroupPdf(groupId)
            if (file != null) {
                app.container.exportRepository.shareFile(file, "application/pdf")
            } else {
                snackbarHostState.showSnackbar(exportFailedMessage)
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = state.group?.name.orEmpty(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onOpenMembers) {
                        Icon(
                            Icons.Outlined.Groups,
                            contentDescription = stringResource(R.string.members_manage),
                        )
                    }
                    IconButton(
                        onClick = {
                            scope.launch {
                                val file = app.container.exportRepository.exportGroupCsv(groupId)
                                if (file != null) {
                                    app.container.exportRepository.shareFile(file, "text/csv")
                                } else {
                                    snackbarHostState.showSnackbar(exportFailedMessage)
                                }
                            }
                        },
                    ) {
                        Icon(
                            Icons.Outlined.FileDownload,
                            contentDescription = stringResource(R.string.export_csv),
                        )
                    }
                    IconButton(onClick = onEditGroup) {
                        Icon(
                            Icons.Outlined.Edit,
                            contentDescription = stringResource(R.string.action_edit),
                        )
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            if (selectedTab == 0) {
                ExtendedFloatingActionButton(
                    onClick = onAddExpense,
                    icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                    text = { Text(stringResource(R.string.expense_new)) },
                )
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            val tabs = listOf(
                stringResource(R.string.tab_expenses),
                stringResource(R.string.tab_balances),
                stringResource(R.string.tab_summary),
            )
            TabRow(selectedTabIndex = selectedTab) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = { Text(title) },
                    )
                }
            }
            when (selectedTab) {
                0 -> ExpensesTab(
                    state = state,
                    onEditExpense = onEditExpense,
                    onDeleteExpense = { pendingDeleteExpenseId = it },
                )

                1 -> BalancesTab(
                    state = state,
                    onSettle = viewModel::settle,
                    onSettleAll = viewModel::settleAll,
                    onRecordTransfer = { showRecordTransfer = true },
                    onDeleteTransfer = { pendingDeleteTransferId = it },
                )

                else -> SummaryTab(
                    state = state,
                    onExportPdf = exportPdf,
                )
            }
        }
    }

    pendingDeleteExpenseId?.let { expenseId ->
        AlertDialog(
            onDismissRequest = { pendingDeleteExpenseId = null },
            title = { Text(stringResource(R.string.expense_delete_title)) },
            text = { Text(stringResource(R.string.expense_delete_text)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDeleteExpenseId = null
                        viewModel.deleteExpense(expenseId)
                    },
                ) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteExpenseId = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    pendingDeleteTransferId?.let { transferId ->
        AlertDialog(
            onDismissRequest = { pendingDeleteTransferId = null },
            title = { Text(stringResource(R.string.delete_transfer_title)) },
            text = { Text(stringResource(R.string.delete_transfer_text)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDeleteTransferId = null
                        viewModel.deleteTransfer(transferId)
                    },
                ) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteTransferId = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    if (showRecordTransfer) {
        RecordTransferDialog(
            members = state.members,
            currency = state.currency,
            onDismiss = { showRecordTransfer = false },
            onConfirm = { fromId, toId, amountMinor, note ->
                showRecordTransfer = false
                viewModel.recordTransfer(fromId, toId, amountMinor, note)
            },
        )
    }
}

// ---------------------------------------------------------------- Expenses tab

@Composable
private fun ExpensesTab(
    state: GroupDetailUiState,
    onEditExpense: (Long) -> Unit,
    onDeleteExpense: (Long) -> Unit,
) {
    if (state.expenses.isEmpty()) {
        EmptyTab(
            title = stringResource(R.string.expenses_empty_title),
            subtitle = stringResource(R.string.expenses_empty_subtitle),
        )
        return
    }
    val memberById = state.members.associateBy { it.id }
    var openExpenseId by remember { mutableStateOf<Long?>(null) }
    var expandedExpenseId by remember { mutableStateOf<Long?>(null) }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(state.expenses, key = { it.expense.id }) { expenseWithDetails ->
            val expense = expenseWithDetails.expense
            val expanded = expandedExpenseId == expense.id
            SwipeRevealRow(
                open = openExpenseId == expense.id,
                onOpenChange = { open ->
                    openExpenseId = if (open) expense.id else null
                },
                onClick = {
                    expandedExpenseId = if (expanded) null else expense.id
                },
                actions = {
                    SwipeAction(
                        icon = Icons.Outlined.Edit,
                        contentDescription = stringResource(R.string.action_edit),
                        background = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        onClick = {
                            openExpenseId = null
                            onEditExpense(expense.id)
                        },
                    )
                    SwipeAction(
                        icon = Icons.Outlined.Delete,
                        contentDescription = stringResource(R.string.action_delete),
                        background = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        onClick = {
                            openExpenseId = null
                            onDeleteExpense(expense.id)
                        },
                    )
                },
            ) {
                Column(modifier = Modifier.padding(vertical = 6.dp)) {
                    ExpenseHeader(
                        state = state,
                        details = expenseWithDetails,
                        memberById = memberById,
                        expanded = expanded,
                    )
                    AnimatedVisibility(
                        visible = expanded,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut(),
                    ) {
                        ExpenseDetails(
                            state = state,
                            details = expenseWithDetails,
                            memberById = memberById,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SwipeAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    background: Color,
    contentColor: Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxHeight()
            .width(76.dp)
            .background(background)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(imageVector = icon, contentDescription = contentDescription, tint = contentColor)
    }
}

@Composable
private fun ExpenseHeader(
    state: GroupDetailUiState,
    details: ExpenseWithDetails,
    memberById: Map<Long, MemberEntity>,
    expanded: Boolean,
) {
    val expense = details.expense
    val payerNames = details.payments
        .mapNotNull { memberById[it.memberId]?.name }
        .joinToString(", ")
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        label = "expenseChevron",
    )
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = expense.category.icon(),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(8.dp),
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = expense.description.ifBlank { expense.category.name },
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = listOfNotNull(
                    stringResource(R.string.paid_by, payerNames.ifBlank { "?" }),
                    if (details.shares.size > 1) {
                        stringResource(R.string.split_between_n, details.shares.size)
                    } else {
                        null
                    },
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = LocalDate.ofEpochDay(expense.dateEpochDay).format(DATE_FORMAT) +
                    (expense.timeMinutesOfDay?.let { " · " + formatTimeOfDay(it) } ?: ""),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = Money.formatMinor(expense.amountMinor, state.currency),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        Icon(
            imageVector = Icons.Outlined.ExpandMore,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .padding(start = 4.dp)
                .size(20.dp)
                .rotate(chevronRotation),
        )
    }
}

@Composable
private fun ExpenseDetails(
    state: GroupDetailUiState,
    details: ExpenseWithDetails,
    memberById: Map<Long, MemberEntity>,
) {
    val shares = state.sharesByExpense[details.expense.id]
    Column(modifier = Modifier.padding(top = 8.dp)) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.paid_by_section),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        details.payments.forEach { payment ->
            AmountLine(
                name = memberById[payment.memberId]?.name ?: "?",
                amountMinor = payment.amountMinor,
                currency = state.currency,
            )
        }
        if (shares != null) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.expense_details_split),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            state.members.forEach { member ->
                val amount = shares[member.id] ?: return@forEach
                AmountLine(
                    name = member.name,
                    amountMinor = amount,
                    currency = state.currency,
                )
            }
        }
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun AmountLine(name: String, amountMinor: Long, currency: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
    ) {
        Text(
            text = name,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = Money.formatMinor(amountMinor, currency),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
        )
    }
}

// ---------------------------------------------------------------- Balances tab

/**
 * Balances and settle-up in one place: each member's net position with the
 * proportional bars, then the suggested transfers with their Settled actions,
 * plus manual transfer recording and history.
 */
@Composable
private fun BalancesTab(
    state: GroupDetailUiState,
    onSettle: (SettlementCalculator.Settlement) -> Unit,
    onSettleAll: () -> Unit,
    onRecordTransfer: () -> Unit,
    onDeleteTransfer: (Long) -> Unit,
) {
    val currency = state.currency
    val maxAbs = state.balances.values.maxOfOrNull { kotlin.math.abs(it) } ?: 0L
    val positive = if (isSystemInDarkTheme()) PositiveGreenDark else PositiveGreen
    val negative = if (isSystemInDarkTheme()) NegativeRedDark else NegativeRed
    val memberById = state.members.associateBy { it.id }
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(
                text = stringResource(R.string.total_spent) + ": " +
                    Money.formatMinor(state.totalSpentMinor, currency),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
        }
        items(state.members, key = { it.id }) { member ->
            val balance = state.balances[member.id] ?: 0L
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    MemberAvatar(name = member.name, colorArgb = member.colorArgb, size = 32.dp)
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = member.name,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f),
                    )
                    val isPositive = balance >= 0
                    Text(
                        text = (if (isPositive) "+" else "−") +
                            Money.formatMinor(kotlin.math.abs(balance), currency),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = when {
                            balance == 0L -> MaterialTheme.colorScheme.onSurfaceVariant
                            isPositive -> positive
                            else -> negative
                        },
                    )
                }
                Spacer(Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                ) {
                    if (balance != 0L && maxAbs > 0) {
                        val fraction = kotlin.math.abs(balance).toFloat() / maxAbs
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(fraction)
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(if (balance > 0) positive else negative),
                        )
                    }
                }
            }
        }

        item {
            Text(
                text = stringResource(R.string.summary_settle),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (state.settlements.isNotEmpty()) {
                    Button(onClick = onSettleAll) {
                        Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.settle_all))
                    }
                }
                OutlinedButton(onClick = onRecordTransfer) {
                    Icon(Icons.Outlined.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.record_transfer))
                }
            }
        }

        if (state.settlements.isEmpty()) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            Icons.Outlined.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(40.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.settled_up),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.settled_up_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        } else {
            items(state.settlements, key = { "${it.fromMemberId}-${it.toMemberId}" }) { settlement ->
                SettlementRow(
                    settlement = settlement,
                    memberById = memberById,
                    currency = currency,
                    action = {
                        OutlinedButton(onClick = { onSettle(settlement) }) {
                            Text(stringResource(R.string.settle_action))
                        }
                    },
                )
            }
        }

        if (state.transfers.isNotEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.transfer_history),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            items(state.transfers, key = { it.id }) { transfer ->
                TransferRow(
                    transfer = transfer,
                    memberById = memberById,
                    currency = currency,
                    onDelete = { onDeleteTransfer(transfer.id) },
                )
            }
        }
    }
}

// ------------------------------------------------------------- Settle components

@Composable
private fun SettlementRow(
    settlement: SettlementCalculator.Settlement,
    memberById: Map<Long, MemberEntity>,
    currency: String,
    action: (@Composable () -> Unit)? = null,
) {
    val from = memberById[settlement.fromMemberId]
    val to = memberById[settlement.toMemberId]
    Row(verticalAlignment = Alignment.CenterVertically) {
        MemberAvatar(
            name = from?.name ?: "?",
            colorArgb = from?.colorArgb ?: 0xFF6F7971,
            size = 36.dp,
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "${from?.name ?: "?"} ${stringResource(R.string.pays)} ${to?.name ?: "?"}",
                style = MaterialTheme.typography.bodyLarge,
            )
            Text(
                text = Money.formatMinor(settlement.amountMinor, currency),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
        }
        action?.invoke()
    }
}

@Composable
private fun TransferRow(
    transfer: TransferEntry,
    memberById: Map<Long, MemberEntity>,
    currency: String,
    onDelete: (() -> Unit)? = null,
) {
    val from = memberById[transfer.fromMemberId]
    val to = memberById[transfer.toMemberId]
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = Icons.Outlined.SwapHoriz,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(24.dp),
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "${from?.name ?: "?"} → ${to?.name ?: "?"}",
                style = MaterialTheme.typography.bodyLarge,
            )
            Text(
                text = listOfNotNull(
                    LocalDate.ofEpochDay(transfer.dateEpochDay).format(DATE_FORMAT),
                    transfer.note.ifBlank { null },
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            text = Money.formatMinor(transfer.amountMinor, currency),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        if (onDelete != null) {
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Outlined.Delete,
                    contentDescription = stringResource(R.string.action_delete),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun RecordTransferDialog(
    members: List<MemberEntity>,
    currency: String,
    onDismiss: () -> Unit,
    onConfirm: (fromId: Long, toId: Long, amountMinor: Long, note: String) -> Unit,
) {
    var fromId by remember { mutableStateOf(members.firstOrNull()?.id ?: 0L) }
    var toId by remember { mutableStateOf(members.getOrNull(1)?.id ?: 0L) }
    var amountText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    val amountMinor = Money.parseToMinor(amountText)
    val valid = fromId != 0L && toId != 0L && fromId != toId && amountMinor != null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.record_transfer_title)) },
        text = {
            Column {
                Text(
                    text = stringResource(R.string.transfer_from),
                    style = MaterialTheme.typography.labelMedium,
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(members, key = { it.id }) { member ->
                        FilterChip(
                            selected = fromId == member.id,
                            onClick = { fromId = member.id },
                            label = { Text(member.name) },
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.transfer_to),
                    style = MaterialTheme.typography.labelMedium,
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(members, key = { it.id }) { member ->
                        FilterChip(
                            selected = toId == member.id,
                            onClick = { toId = member.id },
                            label = { Text(member.name) },
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = amountText,
                    onValueChange = {
                        amountText = it.filter { c -> c.isDigit() || c == '.' || c == ',' }.take(13)
                    },
                    label = { Text(stringResource(R.string.transfer_amount)) },
                    prefix = { Text(currency + " ") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    isError = amountText.isNotEmpty() && amountMinor == null,
                    supportingText = {
                        when {
                            amountText.isNotEmpty() && amountMinor == null ->
                                Text(stringResource(R.string.transfer_invalid_amount))

                            fromId == toId ->
                                Text(stringResource(R.string.transfer_same_member))
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(80) },
                    label = { Text(stringResource(R.string.transfer_note)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (valid) onConfirm(fromId, toId, amountMinor ?: 0L, note)
                },
                enabled = valid,
            ) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

// ----------------------------------------------------------------- Summary tab

private val MatrixTitleWidth = 150.dp
private val MatrixAmountWidth = 96.dp
private val MatrixByWidth = 110.dp
private val MatrixDateWidth = 96.dp
private val MatrixCreatedWidth = 96.dp
private val MatrixMemberWidth = 104.dp
private val MatrixLeadingWidth = MatrixTitleWidth + MatrixAmountWidth + MatrixByWidth

@Composable
private fun SummaryTab(
    state: GroupDetailUiState,
    onExportPdf: () -> Unit,
) {
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Button(onClick = onExportPdf, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.export_pdf))
            }
        }
        item { SummaryTotalsLine(state) }
        item {
            Text(
                text = stringResource(R.string.summary_created_with),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        item { SummaryMatrix(state) }
        item { SuggestedPayments(state) }
        item { ExpenditureTable(state) }
    }
}

/** One compact line above the matrix: total spent, total paid, transfers recorded. */
@Composable
private fun SummaryTotalsLine(state: GroupDetailUiState) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CompactTotal(
            label = stringResource(R.string.total_spent),
            amountMinor = state.totalSpentMinor,
            currency = state.currency,
            modifier = Modifier.weight(1f),
        )
        CompactTotal(
            label = stringResource(R.string.summary_total_paid),
            amountMinor = state.totalPaidMinor,
            currency = state.currency,
            modifier = Modifier.weight(1f),
        )
        CompactTotal(
            label = stringResource(R.string.summary_total_transferred),
            amountMinor = state.totalTransferredMinor,
            currency = state.currency,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun CompactTotal(
    label: String,
    amountMinor: Long,
    currency: String,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = Money.formatMinor(amountMinor, currency),
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * The Splid-style ledger: every expense and payment on its own row, with a
 * paid/owed pair per member. All rows share one horizontal scroll so the
 * columns stay aligned, however many members there are.
 */
@Composable
private fun SummaryMatrix(state: GroupDetailUiState) {
    val memberById = state.members.associateBy { it.id }
    val dark = isSystemInDarkTheme()
    val gold = if (dark) GoldAccentDark else GoldAccent
    val positive = if (dark) PositiveGreenDark else PositiveGreen
    val negative = if (dark) NegativeRedDark else NegativeRed
    val zebra = if (dark) ZebraDark else ZebraLight
    val scroll = rememberScrollState()
    val totalWidth = MatrixLeadingWidth + MatrixMemberWidth * state.members.size

    Column(modifier = Modifier.horizontalScroll(scroll)) {
        Row(
            modifier = Modifier.background(MaterialTheme.colorScheme.primaryContainer),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MatrixHeaderCell(stringResource(R.string.summary_title), MatrixTitleWidth)
            MatrixHeaderCell(stringResource(R.string.summary_amount), MatrixAmountWidth, TextAlign.End)
            MatrixHeaderCell(stringResource(R.string.summary_by), MatrixByWidth)
            MatrixHeaderCell(stringResource(R.string.summary_date), MatrixDateWidth)
            MatrixHeaderCell(stringResource(R.string.summary_created), MatrixCreatedWidth)
            state.members.forEach { member ->
                MatrixHeaderCell(member.name, MatrixMemberWidth)
            }
        }
        Box(Modifier.width(totalWidth).height(2.dp).background(gold))

        state.report.rows.forEachIndexed { index, row ->
            val background = if (index % 2 == 1) zebra else Color.Transparent
            Row(
                modifier = Modifier.background(background),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MatrixBodyCell(row.title, MatrixTitleWidth)
                MatrixBodyCell(Money.formatPlainMinor(row.amountMinor), MatrixAmountWidth, TextAlign.End)
                MatrixBodyCell(
                    text = row.payerIds.mapNotNull { memberById[it]?.name }.joinToString(", "),
                    width = MatrixByWidth,
                )
                MatrixDateCell(row, MatrixDateWidth)
                MatrixBodyCell(formatCreatedOn(row.createdAtMillis), MatrixCreatedWidth)
                state.members.forEach { member ->
                    MemberAmountCell(row.cells[member.id], MatrixMemberWidth, positive, negative)
                }
            }
        }

        Box(Modifier.width(totalWidth).height(2.dp).background(gold))
        Row(
            modifier = Modifier.background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MatrixBodyCell(stringResource(R.string.summary_net), MatrixTitleWidth, bold = true)
            MatrixBodyCell("", MatrixAmountWidth)
            MatrixBodyCell("", MatrixByWidth)
            MatrixBodyCell("", MatrixDateWidth)
            MatrixBodyCell("", MatrixCreatedWidth)
            state.members.forEach { member ->
                val net = state.report.netByMember[member.id] ?: 0L
                MatrixBodyCell(
                    text = signedMoney(net),
                    width = MatrixMemberWidth,
                    align = TextAlign.End,
                    bold = true,
                    color = when {
                        net > 0 -> positive
                        net < 0 -> negative
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        }
        Box(Modifier.width(totalWidth).height(3.dp).background(gold))
    }
}

/** Suggested settlements, kept roughly as wide as the first three columns. */
@Composable
private fun SuggestedPayments(state: GroupDetailUiState) {
    val memberById = state.members.associateBy { it.id }
    Card(
        modifier = Modifier
            .widthIn(max = MatrixLeadingWidth)
            .fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.summary_suggested_payments),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            if (state.settlements.isEmpty()) {
                Text(
                    text = stringResource(R.string.settled_up),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                state.settlements.forEach { settlement ->
                    SettlementRow(
                        settlement = settlement,
                        memberById = memberById,
                        currency = state.currency,
                    )
                }
            }
        }
    }
}

/** How much of the total each member consumed (their own share), transfers excluded. */
@Composable
private fun ExpenditureTable(state: GroupDetailUiState) {
    if (state.expenses.isEmpty()) return
    val total = state.totalSpentMinor
    val shares = state.summary.memberLines.associate { it.memberId to it.shareMinor }
    val dark = isSystemInDarkTheme()
    val gold = if (dark) GoldAccentDark else GoldAccent
    val zebra = if (dark) ZebraDark else ZebraLight

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(vertical = 12.dp)) {
            Text(
                text = stringResource(R.string.summary_expenditure),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 12.dp),
            )
            Spacer(Modifier.height(8.dp))

            Row(modifier = Modifier.background(MaterialTheme.colorScheme.primaryContainer)) {
                ExpenditureCell(
                    text = stringResource(R.string.summary_member),
                    modifier = Modifier.weight(1f),
                    bold = true,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                ExpenditureCell(
                    text = stringResource(R.string.summary_share),
                    modifier = Modifier.width(100.dp),
                    align = TextAlign.End,
                    bold = true,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                ExpenditureCell(
                    text = stringResource(R.string.summary_percent),
                    modifier = Modifier.width(64.dp),
                    align = TextAlign.End,
                    bold = true,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            Box(Modifier.fillMaxWidth().height(2.dp).background(gold))

            state.members.forEachIndexed { index, member ->
                val share = shares[member.id] ?: 0L
                Row(
                    modifier = Modifier.background(if (index % 2 == 1) zebra else Color.Transparent),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MemberAvatar(name = member.name, colorArgb = member.colorArgb, size = 24.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = member.name,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    ExpenditureCell(
                        text = Money.formatPlainMinor(share),
                        modifier = Modifier.width(100.dp),
                        align = TextAlign.End,
                    )
                    ExpenditureCell(
                        text = percentText(share, total),
                        modifier = Modifier.width(64.dp),
                        align = TextAlign.End,
                    )
                }
            }

            Box(Modifier.fillMaxWidth().height(2.dp).background(gold))
            Row(modifier = Modifier.background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))) {
                ExpenditureCell(
                    text = stringResource(R.string.summary_total),
                    modifier = Modifier.weight(1f),
                    bold = true,
                )
                ExpenditureCell(
                    text = Money.formatPlainMinor(total),
                    modifier = Modifier.width(100.dp),
                    align = TextAlign.End,
                    bold = true,
                )
                ExpenditureCell(
                    text = percentText(total, total),
                    modifier = Modifier.width(64.dp),
                    align = TextAlign.End,
                    bold = true,
                )
            }
            Box(Modifier.fillMaxWidth().height(3.dp).background(gold))
        }
    }
}

@Composable
private fun ExpenditureCell(
    text: String,
    modifier: Modifier,
    align: TextAlign = TextAlign.Start,
    bold: Boolean = false,
    color: Color = Color.Unspecified,
) {
    Text(
        text = text,
        modifier = modifier.padding(horizontal = 12.dp, vertical = 8.dp),
        style = MaterialTheme.typography.labelSmall,
        textAlign = align,
        fontWeight = if (bold) FontWeight.SemiBold else null,
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

private fun percentText(share: Long, total: Long): String =
    if (total <= 0L) "0.0%" else String.format(Locale.US, "%.1f%%", share * 100.0 / total)

@Composable
private fun MatrixHeaderCell(
    text: String,
    width: Dp,
    align: TextAlign = TextAlign.Start,
) {
    Text(
        text = text,
        modifier = Modifier
            .width(width)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onPrimaryContainer,
        textAlign = align,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun MatrixBodyCell(
    text: String,
    width: Dp,
    align: TextAlign = TextAlign.Start,
    bold: Boolean = false,
    color: Color = Color.Unspecified,
) {
    Text(
        text = text,
        modifier = Modifier
            .width(width)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        style = MaterialTheme.typography.labelSmall,
        textAlign = align,
        fontWeight = if (bold) FontWeight.SemiBold else null,
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/** Date on the first line, the optional time of day on the second. */
@Composable
private fun MatrixDateCell(row: ReportBuilder.Row, width: Dp) {
    Column(
        modifier = Modifier
            .width(width)
            .padding(horizontal = 8.dp, vertical = 6.dp),
    ) {
        Text(
            text = LocalDate.ofEpochDay(row.dateEpochDay).format(DATE_FORMAT),
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        val minutes = row.timeMinutesOfDay
        if (minutes != null) {
            Text(
                text = String.format(Locale.US, "%02d:%02d", minutes / 60, minutes % 60),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

/** Paid on the left in green, owed on the right in red. */
@Composable
private fun MemberAmountCell(
    cell: ReportBuilder.Cell?,
    width: Dp,
    positive: Color,
    negative: Color,
) {
    Row(
        modifier = Modifier
            .width(width)
            .padding(horizontal = 6.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = cell?.paidMinor?.takeIf { it != 0L }?.let(Money::formatMinorForInput).orEmpty(),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.labelSmall,
            color = positive,
            maxLines = 1,
            overflow = TextOverflow.Clip,
        )
        Text(
            text = cell?.owedMinor?.takeIf { it != 0L }
                ?.let { "−" + Money.formatMinorForInput(it) }
                .orEmpty(),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.labelSmall,
            color = negative,
            textAlign = TextAlign.End,
            maxLines = 1,
            overflow = TextOverflow.Clip,
        )
    }
}

private fun formatCreatedOn(millis: Long): String {
    if (millis <= 0L) return "—"
    return Instant.ofEpochMilli(millis)
        .atZone(ZoneId.systemDefault())
        .toLocalDate()
        .format(DATE_FORMAT)
}

private fun formatTimeOfDay(minutes: Int): String =
    String.format(Locale.US, "%02d:%02d", minutes / 60, minutes % 60)

private fun signedMoney(minor: Long): String {
    val sign = when {
        minor > 0 -> "+"
        minor < 0 -> "−"
        else -> ""
    }
    return sign + Money.formatMinorForInput(kotlin.math.abs(minor))
}

// ----------------------------------------------------------------------- Misc

@Composable
private fun EmptyTab(
    title: String,
    subtitle: String,
    icon: @Composable (Color) -> Unit = { tint ->
        Icon(
            Icons.AutoMirrored.Outlined.ReceiptLong,
            contentDescription = null,
            modifier = Modifier.size(64.dp),
            tint = tint,
        )
    },
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            icon(MaterialTheme.colorScheme.outline)
            Spacer(Modifier.height(16.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
