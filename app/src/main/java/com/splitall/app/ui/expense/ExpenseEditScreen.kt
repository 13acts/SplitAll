package com.splitall.app.ui.expense

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.splitall.app.R
import com.splitall.app.SplitAllApp
import com.splitall.app.data.model.ExpenseCategory
import com.splitall.app.data.model.SplitMethod
import com.splitall.app.engine.Money
import com.splitall.app.engine.SplitSpec
import com.splitall.app.ui.ViewModelFactory
import com.splitall.app.ui.components.MemberAvatar
import com.splitall.app.ui.components.currencySymbol
import com.splitall.app.ui.components.icon
import com.splitall.app.ui.components.label
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.DecimalFormatSymbols
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val DATE_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE d MMM yyyy")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpenseEditScreen(
    groupId: Long,
    expenseId: Long,
    onDone: () -> Unit,
) {
    val app = androidx.compose.ui.platform.LocalContext.current.applicationContext as SplitAllApp
    val viewModel: ExpenseEditViewModel = viewModel(
        key = "expense_${groupId}_$expenseId",
        factory = ViewModelFactory {
            ExpenseEditViewModel(
                groupId = groupId,
                expenseId = expenseId,
                groupRepository = app.container.groupRepository,
                expenseRepository = app.container.expenseRepository,
            )
        },
    )
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var amountPadOpen by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val sheetScope = rememberCoroutineScope()
    val amountSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    LaunchedEffect(state.saved) { if (state.saved) onDone() }
    LaunchedEffect(state.deleted) { if (state.deleted) onDone() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        stringResource(
                            if (state.isEdit) R.string.expense_edit_title else R.string.expense_new_title,
                        ),
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onDone) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                },
                actions = {
                    if (state.isEdit) {
                        IconButton(onClick = { showDeleteDialog = true }) {
                            Icon(
                                Icons.Outlined.Delete,
                                contentDescription = stringResource(R.string.action_delete),
                            )
                        }
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 16.dp),
        ) {
            if (state.loading) {
                Spacer(Modifier.height(32.dp))
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    androidx.compose.material3.CircularProgressIndicator()
                }
                return@Column
            }

            // ---- Amount ----
            val evaluated = state.amountMinor
            Box(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = state.amountText,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text(stringResource(R.string.amount_label)) },
                    placeholder = { Text(stringResource(R.string.amount_hint)) },
                    prefix = { Text(currencySymbol(state.groupCurrency) + " ") },
                    isError = state.amountText.isNotEmpty() && evaluated == null,
                    supportingText = {
                        when {
                            state.amountText.isEmpty() -> Unit
                            evaluated == null -> Text(stringResource(R.string.error_amount))
                            state.amountIsExpression -> Text(
                                stringResource(
                                    R.string.split_preview,
                                    Money.formatMinor(evaluated, state.groupCurrency),
                                ),
                            )
                        }
                    },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.fillMaxWidth(),
                )
                // Taps open the custom keypad instead of the system keyboard.
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .clickable {
                            focusManager.clearFocus()
                            keyboardController?.hide()
                            amountPadOpen = true
                        },
                )
            }
            Spacer(Modifier.height(8.dp))

            // ---- Description ----
            OutlinedTextField(
                value = state.description,
                onValueChange = viewModel::setDescription,
                label = { Text(stringResource(R.string.description_label)) },
                placeholder = { Text(stringResource(R.string.description_placeholder)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))

            // ---- Date & time ----
            var datePickerOpen by remember { mutableStateOf(false) }
            var timePickerOpen by remember { mutableStateOf(false) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = LocalDate.ofEpochDay(state.dateEpochDay).format(DATE_FORMAT),
                    onValueChange = {},
                    readOnly = true,
                    label = { Text(stringResource(R.string.date_label)) },
                    trailingIcon = {
                        IconButton(onClick = { datePickerOpen = true }) {
                            Icon(
                                Icons.Outlined.CalendarMonth,
                                contentDescription = stringResource(R.string.date_label),
                            )
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.weight(1.6f),
                )
                OutlinedTextField(
                    value = state.timeMinutesOfDay?.let(::formatTimeOfDay).orEmpty(),
                    onValueChange = {},
                    readOnly = true,
                    label = { Text(stringResource(R.string.time_label)) },
                    placeholder = { Text(stringResource(R.string.time_add)) },
                    trailingIcon = {
                        IconButton(onClick = { timePickerOpen = true }) {
                            Icon(
                                Icons.Outlined.Schedule,
                                contentDescription = stringResource(R.string.time_label),
                            )
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }
            if (timePickerOpen) {
                val initial = state.timeMinutesOfDay ?: (12 * 60)
                val pickerState = rememberTimePickerState(
                    initialHour = initial / 60,
                    initialMinute = initial % 60,
                    is24Hour = true,
                )
                AlertDialog(
                    onDismissRequest = { timePickerOpen = false },
                    title = { Text(stringResource(R.string.time_label)) },
                    text = { TimePicker(state = pickerState) },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                viewModel.setTime(pickerState.hour * 60 + pickerState.minute)
                                timePickerOpen = false
                            },
                        ) { Text(stringResource(R.string.action_ok)) }
                    },
                    dismissButton = {
                        Row {
                            TextButton(
                                onClick = {
                                    viewModel.setTime(null)
                                    timePickerOpen = false
                                },
                            ) { Text(stringResource(R.string.time_none)) }
                            TextButton(onClick = { timePickerOpen = false }) {
                                Text(stringResource(R.string.action_cancel))
                            }
                        }
                    },
                )
            }
            if (datePickerOpen) {
                val pickerState = rememberDatePickerState(
                    initialSelectedDateMillis = state.dateEpochDay * 86_400_000L,
                )
                DatePickerDialog(
                    onDismissRequest = { datePickerOpen = false },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                pickerState.selectedDateMillis?.let { millis ->
                                    viewModel.setDate(Math.floorDiv(millis, 86_400_000L))
                                }
                                datePickerOpen = false
                            },
                        ) { Text(stringResource(R.string.action_ok)) }
                    },
                    dismissButton = {
                        TextButton(onClick = { datePickerOpen = false }) {
                            Text(stringResource(R.string.action_cancel))
                        }
                    },
                ) {
                    DatePicker(state = pickerState)
                }
            }
            Spacer(Modifier.height(12.dp))

            // ---- Category ----
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 4.dp),
            ) {
                items(ExpenseCategory.entries) { category ->
                    FilterChip(
                        selected = state.category == category,
                        onClick = { viewModel.setCategory(category) },
                        label = { Text(category.label()) },
                        leadingIcon = {
                            Icon(
                                imageVector = category.icon(),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                    )
                }
            }
            Spacer(Modifier.height(16.dp))

            // ---- Paid by ----
            SectionTitle(stringResource(R.string.paid_by_section))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(R.string.multiple_payers),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = state.multiplePayers,
                    onCheckedChange = viewModel::toggleMultiplePayers,
                )
            }
            if (!state.multiplePayers) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 4.dp),
                ) {
                    items(state.members, key = { it.id }) { member ->
                        FilterChip(
                            selected = state.singlePayerId == member.id,
                            onClick = { viewModel.setSinglePayer(member.id) },
                            label = { Text(member.name) },
                        )
                    }
                }
            } else {
                state.members.forEach { member ->
                    val text = state.payerAmounts[member.id].orEmpty()
                    val flash = autoFillFlash(
                        active = state.autoFilledPayerId == member.id,
                        tick = state.autoFillTick,
                    )
                    OutlinedTextField(
                        value = text,
                        onValueChange = { viewModel.setPayerAmount(member.id, it) },
                        label = { Text(member.name) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        leadingIcon = {
                            MemberAvatar(
                                name = member.name,
                                colorArgb = member.colorArgb,
                                size = 28.dp,
                            )
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = flash,
                            unfocusedContainerColor = flash,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                    )
                }
                val remaining = state.payerRemainingMinor
                if (state.amountMinor != null && remaining != null && remaining != 0L) {
                    RemainingHint(
                        text = stringResource(
                            R.string.remaining_amount,
                            Money.formatMinor(Math.abs(remaining), state.groupCurrency),
                        ),
                        isError = true,
                    )
                } else if (state.amountMinor != null && !state.payersValid) {
                    RemainingHint(text = stringResource(R.string.error_payers), isError = true)
                }
            }
            Spacer(Modifier.height(16.dp))

            // ---- Split between ----
            SectionTitle(stringResource(R.string.split_between_section))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TextButton(onClick = viewModel::selectAllParticipants) {
                    Text(stringResource(R.string.select_all))
                }
                TextButton(onClick = viewModel::selectNoParticipants) {
                    Text(stringResource(R.string.select_none))
                }
            }
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 4.dp),
            ) {
                items(state.members, key = { it.id }) { member ->
                    FilterChip(
                        selected = member.id in state.participants,
                        onClick = { viewModel.toggleParticipant(member.id) },
                        label = { Text(member.name) },
                    )
                }
            }
            if (state.participants.isEmpty()) {
                RemainingHint(text = stringResource(R.string.error_participants), isError = true)
            }
            Spacer(Modifier.height(12.dp))

            // ---- Split method ----
            val methods = listOf(
                SplitMethod.EQUAL to stringResource(R.string.split_method_equal),
                SplitMethod.EXACT to stringResource(R.string.split_method_exact),
                SplitMethod.SHARES to stringResource(R.string.split_method_shares),
                SplitMethod.PERCENT to stringResource(R.string.split_method_percent),
            )
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                methods.forEachIndexed { index, (method, label) ->
                    SegmentedButton(
                        selected = state.splitMethod == method,
                        onClick = { viewModel.setSplitMethod(method) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = methods.size),
                    ) {
                        Text(label)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))

            when (state.splitMethod) {
                SplitMethod.EQUAL -> {
                    val previews = state.previewAmounts.values
                    if (state.amountMinor != null && previews.isNotEmpty()) {
                        val min = previews.min()
                        val max = previews.max()
                        Text(
                            text = if (min == max) {
                                stringResource(
                                    R.string.each_pays,
                                    Money.formatMinor(min, state.groupCurrency),
                                )
                            } else {
                                stringResource(
                                    R.string.each_pays_range,
                                    Money.formatMinor(min, state.groupCurrency),
                                    Money.formatMinor(max, state.groupCurrency),
                                )
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                SplitMethod.EXACT -> {
                    ParticipantValueRows(
                        state = state,
                        onValueChange = viewModel::setShareValue,
                        keyboardType = KeyboardType.Decimal,
                    )
                    val remaining = state.exactRemainingMinor
                    if (state.amountMinor != null && remaining != null && remaining != 0L) {
                        RemainingHint(
                            text = stringResource(
                                R.string.remaining_amount,
                                Money.formatMinor(Math.abs(remaining), state.groupCurrency),
                            ),
                            isError = true,
                        )
                    } else if (state.amountMinor != null && state.splitSpec == null && state.participants.isNotEmpty()) {
                        RemainingHint(text = stringResource(R.string.error_exact), isError = true)
                    }
                }

                SplitMethod.SHARES -> {
                    ParticipantValueRows(
                        state = state,
                        onValueChange = viewModel::setShareValue,
                        keyboardType = KeyboardType.Number,
                    )
                    if (state.splitSpec == null && state.participants.isNotEmpty()) {
                        RemainingHint(text = stringResource(R.string.error_shares), isError = true)
                    }
                }

                SplitMethod.PERCENT -> {
                    ParticipantValueRows(
                        state = state,
                        onValueChange = viewModel::setShareValue,
                        keyboardType = KeyboardType.Decimal,
                    )
                    val allocated = state.percentAllocatedBp
                    if (allocated != null) {
                        val allocatedText = String.format(
                            java.util.Locale.getDefault(),
                            "%.1f",
                            allocated / 100.0,
                        )
                        RemainingHint(
                            text = stringResource(R.string.allocated_percent, allocatedText),
                            isError = allocated != SplitSpec.TOTAL_BP,
                        )
                    } else if (state.participants.isNotEmpty()) {
                        RemainingHint(text = stringResource(R.string.error_percent), isError = true)
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
            Button(
                onClick = viewModel::save,
                enabled = state.canSave,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
            ) {
                Text(stringResource(R.string.action_save))
            }
            Spacer(Modifier.height(32.dp))
        }
    }

    if (amountPadOpen) {
        ModalBottomSheet(
            onDismissRequest = { amountPadOpen = false },
            sheetState = amountSheetState,
        ) {
            AmountKeypad(
                amountText = state.amountText,
                currency = state.groupCurrency,
                previewMinor = state.amountMinor,
                onKey = viewModel::pressAmountKey,
                onBackspace = viewModel::backspaceAmount,
                onClear = viewModel::clearAmount,
                onDone = {
                    sheetScope.launch {
                        amountSheetState.hide()
                        amountPadOpen = false
                    }
                },
            )
        }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text(stringResource(R.string.expense_delete_title)) },
            text = { Text(stringResource(R.string.expense_delete_text)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        viewModel.delete()
                    },
                ) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
    )
}

@Composable
private fun RemainingHint(text: String, isError: Boolean) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(vertical = 2.dp),
    )
}

/**
 * Calculator-style keypad shown in a bottom sheet. The amount field itself is
 * read-only, so this is the only way to edit it and no system keyboard opens.
 */
@Composable
private fun AmountKeypad(
    amountText: String,
    currency: String,
    previewMinor: Long?,
    onKey: (String) -> Unit,
    onBackspace: () -> Unit,
    onClear: () -> Unit,
    onDone: () -> Unit,
) {
    val decimalSeparator = DecimalFormatSymbols.getInstance().decimalSeparator.toString()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.amount_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = amountText.ifEmpty { "0" },
                    style = MaterialTheme.typography.headlineSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = when {
                    amountText.isEmpty() -> ""
                    previewMinor == null -> stringResource(R.string.error_amount)
                    else -> stringResource(
                        R.string.split_preview,
                        Money.formatMinor(previewMinor, currency),
                    )
                },
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.End,
                color = if (previewMinor == null && amountText.isNotEmpty()) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.primary
                },
            )
        }
        Spacer(Modifier.height(4.dp))

        val rows = listOf(
            listOf("7", "8", "9", "÷"),
            listOf("4", "5", "6", "×"),
            listOf("1", "2", "3", "−"),
            listOf("0", decimalSeparator, "⌫", "+"),
            listOf("(", ")", "C", "Done"),
        )
        rows.forEach { keys ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                keys.forEach { key ->
                    KeypadButton(
                        key = key,
                        onKey = onKey,
                        onBackspace = onBackspace,
                        onClear = onClear,
                        onDone = onDone,
                    )
                }
            }
        }
    }
}

@Composable
private fun RowScope.KeypadButton(
    key: String,
    onKey: (String) -> Unit,
    onBackspace: () -> Unit,
    onClear: () -> Unit,
    onDone: () -> Unit,
) {
    val modifier = Modifier
        .weight(1f)
        .height(52.dp)
    val padding = PaddingValues(0.dp)
    val shape = RoundedCornerShape(12.dp)
    when (key) {
        "Done" -> Button(onClick = onDone, modifier = modifier, contentPadding = padding, shape = shape) {
            Text(stringResource(R.string.action_done))
        }

        "⌫" -> OutlinedButton(
            onClick = onBackspace,
            modifier = modifier,
            contentPadding = padding,
            shape = shape,
        ) {
            Icon(
                Icons.AutoMirrored.Filled.Backspace,
                contentDescription = stringResource(R.string.action_backspace),
                modifier = Modifier.size(18.dp),
            )
        }

        "C" -> OutlinedButton(
            onClick = onClear,
            modifier = modifier,
            contentPadding = padding,
            shape = shape,
        ) {
            Text(stringResource(R.string.calculator_clear), style = MaterialTheme.typography.titleMedium)
        }

        "+", "−", "×", "÷", "(", ")" -> OutlinedButton(
            onClick = { onKey(key) },
            modifier = modifier,
            contentPadding = padding,
            shape = shape,
        ) {
            Text(key, style = MaterialTheme.typography.titleMedium)
        }

        else -> FilledTonalButton(
            onClick = { onKey(key) },
            modifier = modifier,
            contentPadding = padding,
            shape = shape,
        ) {
            Text(key, style = MaterialTheme.typography.titleMedium)
        }
    }
}

private fun formatTimeOfDay(minutes: Int): String =
    String.format(Locale.US, "%02d:%02d", minutes / 60, minutes % 60)

/** Rows with a text input per participant for EXACT / SHARES / PERCENT methods. */
@Composable
private fun ParticipantValueRows(
    state: ExpenseEditUiState,
    onValueChange: (Long, String) -> Unit,
    keyboardType: KeyboardType,
) {
    val members = state.members.filter { it.id in state.participants }
    members.forEach { member ->
        val value = state.shareValues[member.id].orEmpty()
        val preview = state.previewAmounts[member.id]
        val flash = autoFillFlash(
            active = state.autoFilledShareId == member.id,
            tick = state.autoFillTick,
        )
        OutlinedTextField(
            value = value,
            onValueChange = { onValueChange(member.id, it) },
            label = { Text(member.name) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            leadingIcon = {
                MemberAvatar(name = member.name, colorArgb = member.colorArgb, size = 28.dp)
            },
            supportingText = if (preview != null) {
                {
                    Text(
                        text = stringResource(
                            R.string.split_preview,
                            Money.formatMinor(preview, state.groupCurrency),
                        ),
                    )
                }
            } else {
                null
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = flash,
                unfocusedContainerColor = flash,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
        )
    }
}

/**
 * Briefly tints a field after it was filled automatically. The tint fades back
 * to transparent so the user notices the value appeared, without a permanent
 * highlight that would look like an error state.
 */
@Composable
private fun autoFillFlash(active: Boolean, tick: Int): Color {
    var flashOn by remember { mutableStateOf(false) }
    LaunchedEffect(tick, active) {
        if (active) {
            flashOn = true
            delay(650)
            flashOn = false
        } else {
            flashOn = false
        }
    }
    val color by animateColorAsState(
        targetValue = if (flashOn) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
        animationSpec = tween(350),
        label = "autoFillFlash",
    )
    return color
}
