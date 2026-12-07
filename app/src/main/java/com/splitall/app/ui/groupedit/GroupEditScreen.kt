package com.splitall.app.ui.groupedit

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.splitall.app.R
import com.splitall.app.SplitAllApp
import com.splitall.app.ui.ViewModelFactory
import com.splitall.app.ui.components.CURRENCY_LIST
import com.splitall.app.ui.components.currencySymbol

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupEditScreen(
    groupId: Long,
    onDone: () -> Unit,
) {
    val app = LocalContext.current.applicationContext as SplitAllApp
    val viewModel: GroupEditViewModel = viewModel(
        key = "groupEdit_$groupId",
        factory = ViewModelFactory {
            GroupEditViewModel(groupId, app.container.groupRepository, app.container.settings)
        },
    )
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val blockedMemberName = state.blockedMemberName
    val blockedMessage = if (blockedMemberName != null) {
        stringResource(R.string.member_in_use, blockedMemberName.ifBlank { "?" })
    } else {
        ""
    }

    LaunchedEffect(state.saved) {
        if (state.saved) onDone()
    }

    LaunchedEffect(blockedMemberName) {
        if (blockedMemberName != null) {
            snackbarHostState.showSnackbar(blockedMessage)
            viewModel.dismissError()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        stringResource(
                            if (state.isEdit) R.string.group_edit_title else R.string.group_edit_new_title,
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
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        if (state.loading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 16.dp),
        ) {
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = state.name,
                onValueChange = viewModel::setName,
                label = { Text(stringResource(R.string.group_name_label)) },
                placeholder = { Text(stringResource(R.string.group_name_placeholder)) },
                singleLine = true,
                isError = !state.hasName,
                supportingText = if (!state.hasName) {
                    { Text(stringResource(R.string.group_error_name)) }
                } else {
                    null
                },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(16.dp))

            // Currency picker
            var currencyMenuOpen by remember { mutableStateOf(false) }
            Box {
                OutlinedTextField(
                    value = state.currency,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text(stringResource(R.string.group_currency_label)) },
                    supportingText = { Text(stringResource(R.string.group_currency_hint)) },
                    trailingIcon = {
                        Text(
                            text = currencySymbol(state.currency),
                            style = MaterialTheme.typography.titleMedium,
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                // Transparent click target so tapping the read-only field opens the menu
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .clickable { currencyMenuOpen = true },
                )
                DropdownMenu(
                    expanded = currencyMenuOpen,
                    onDismissRequest = { currencyMenuOpen = false },
                ) {
                    CURRENCY_LIST.forEach { currency ->
                        DropdownMenuItem(
                            text = { Text(currency.label()) },
                            onClick = {
                                viewModel.setCurrency(currency.code)
                                currencyMenuOpen = false
                            },
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.members_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(8.dp))

            state.memberRows.forEachIndexed { index, row ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(Color(row.colorArgb)),
                    )
                    Spacer(Modifier.width(12.dp))
                    OutlinedTextField(
                        value = row.name,
                        onValueChange = { viewModel.renameMember(index, it) },
                        placeholder = { Text(stringResource(R.string.member_placeholder, index + 1)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { viewModel.removeMember(index) }) {
                        Icon(
                            Icons.Outlined.Delete,
                            contentDescription = stringResource(R.string.action_delete),
                        )
                    }
                }
            }

            TextButton(onClick = viewModel::addMember) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.add_member))
            }

            Spacer(Modifier.height(8.dp))
            if (!state.hasMember) {
                Text(
                    text = stringResource(R.string.group_error_member),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
                Spacer(Modifier.height(4.dp))
            }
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
}
