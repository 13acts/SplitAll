package com.splitall.app.ui.group

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.splitall.app.R
import com.splitall.app.SplitAllApp
import com.splitall.app.data.db.entity.MemberEntity
import com.splitall.app.engine.Money
import com.splitall.app.engine.SettlementCalculator
import com.splitall.app.ui.ViewModelFactory
import com.splitall.app.ui.components.MemberAvatar
import com.splitall.app.ui.components.icon
import com.splitall.app.ui.theme.NegativeRed
import com.splitall.app.ui.theme.NegativeRedDark
import com.splitall.app.ui.theme.PositiveGreen
import com.splitall.app.ui.theme.PositiveGreenDark
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val DATE_FORMAT: DateTimeFormatter =
    DateTimeFormatter.ofPattern("d MMM yyyy")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupDetailScreen(
    groupId: Long,
    onEditGroup: () -> Unit,
    onAddExpense: () -> Unit,
    onEditExpense: (Long) -> Unit,
    onBack: () -> Unit,
) {
    val app = LocalContext.current.applicationContext as SplitAllApp
    val viewModel: GroupDetailViewModel = viewModel(
        key = "groupDetail_$groupId",
        factory = ViewModelFactory {
            GroupDetailViewModel(
                groupId = groupId,
                groupRepository = app.container.groupRepository,
                expenseRepository = app.container.expenseRepository,
            )
        },
    )
    val state by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val exportFailedMessage = stringResource(R.string.export_failed)

    var selectedTab by remember { mutableIntStateOf(0) }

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
                stringResource(R.string.tab_settle),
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
                0 -> ExpensesTab(state = state, onEditExpense = onEditExpense)
                1 -> BalancesTab(state = state)
                else -> SettleTab(state = state)
            }
        }
    }
}

@Composable
private fun ExpensesTab(
    state: GroupDetailUiState,
    onEditExpense: (Long) -> Unit,
) {
    if (state.expenses.isEmpty()) {
        EmptyTab(
            title = stringResource(R.string.expenses_empty_title),
            subtitle = stringResource(R.string.expenses_empty_subtitle),
        )
        return
    }
    val memberById = state.members.associateBy { it.id }
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(state.expenses, key = { it.expense.id }) { expenseWithDetails ->
            val expense = expenseWithDetails.expense
            val payerNames = expenseWithDetails.payments
                .mapNotNull { memberById[it.memberId]?.name }
                .joinToString(", ")
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onEditExpense(expenseWithDetails.expense.id) }
                    .padding(vertical = 4.dp),
            ) {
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
                            if (expenseWithDetails.shares.size > 1) {
                                stringResource(
                                    R.string.split_between_n,
                                    expenseWithDetails.shares.size,
                                )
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
                        text = LocalDate.ofEpochDay(expense.dateEpochDay).format(DATE_FORMAT),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = Money.formatMinor(expense.amountMinor, state.group?.currency ?: "EUR"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun BalancesTab(state: GroupDetailUiState) {
    val currency = state.group?.currency ?: "EUR"
    val maxAbs = state.balances.values.maxOfOrNull { kotlin.math.abs(it) } ?: 0L
    val positive = MaterialTheme.colorScheme.run {
        if (androidx.compose.foundation.isSystemInDarkTheme()) PositiveGreenDark else PositiveGreen
    }
    val negative = MaterialTheme.colorScheme.run {
        if (androidx.compose.foundation.isSystemInDarkTheme()) NegativeRedDark else NegativeRed
    }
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
                androidx.compose.foundation.layout.Box(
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
    }
}

@Composable
private fun SettleTab(state: GroupDetailUiState) {
    if (state.settlements.isEmpty()) {
        EmptyTab(
            title = stringResource(R.string.settled_up),
            subtitle = stringResource(R.string.settled_up_hint),
            icon = { tint ->
                Icon(
                    Icons.Outlined.CheckCircle,
                    contentDescription = null,
                    modifier = Modifier.size(64.dp),
                    tint = tint,
                )
            },
        )
        return
    }
    val currency = state.group?.currency ?: "EUR"
    val memberById = state.members.associateBy { it.id }
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        items(state.settlements, key = { "${it.fromMemberId}-${it.toMemberId}" }) { settlement ->
            SettlementRow(settlement, memberById, currency)
        }
    }
}

@Composable
private fun SettlementRow(
    settlement: SettlementCalculator.Settlement,
    memberById: Map<Long, MemberEntity>,
    currency: String,
) {
    val from = memberById[settlement.fromMemberId]
    val to = memberById[settlement.toMemberId]
    Row(verticalAlignment = Alignment.CenterVertically) {
        MemberAvatar(name = from?.name ?: "?", colorArgb = from?.colorArgb ?: 0xFF6F7971, size = 36.dp)
        Spacer(Modifier.width(12.dp))
        Text(
            text = "${from?.name ?: "?"} ${stringResource(R.string.pays)} ${to?.name ?: "?"}",
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = Money.formatMinor(settlement.amountMinor, currency),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun EmptyTab(
    title: String,
    subtitle: String,
    icon: @Composable (androidx.compose.ui.graphics.Color) -> Unit =
        { tint ->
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
