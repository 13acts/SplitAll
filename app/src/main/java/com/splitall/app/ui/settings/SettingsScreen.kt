package com.splitall.app.ui.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.splitall.app.BuildConfig
import com.splitall.app.R
import com.splitall.app.SplitAllApp
import com.splitall.app.data.prefs.ThemeMode
import com.splitall.app.ui.components.CURRENCY_LIST
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val app = LocalContext.current.applicationContext as SplitAllApp
    val settings = app.container.settings
    val exportRepository = app.container.exportRepository
    val themeMode by settings.themeMode.collectAsState()
    val defaultCurrency by settings.defaultCurrency.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val restoreDoneMessage = stringResource(R.string.restore_done)
    val restoreFailedMessage = stringResource(R.string.restore_failed)
    val backupFailedMessage = stringResource(R.string.backup_failed)

    var currencyDialogOpen by remember { mutableStateOf(false) }
    var pendingRestoreUri by remember { mutableStateOf<Uri?>(null) }

    val restoreLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) pendingRestoreUri = uri
    }

    LaunchedEffect(pendingRestoreUri) {
        val uri = pendingRestoreUri ?: return@LaunchedEffect
        pendingRestoreUri = null
        val result = exportRepository.restoreJson(uri)
        snackbarHostState.showSnackbar(if (result >= 0) restoreDoneMessage else restoreFailedMessage)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
        ) {
            SettingsHeader(stringResource(R.string.settings_appearance))
            ThemeModeRow(
                label = stringResource(R.string.theme_system),
                selected = themeMode == ThemeMode.SYSTEM,
            ) { settings.setThemeMode(ThemeMode.SYSTEM) }
            ThemeModeRow(
                label = stringResource(R.string.theme_light),
                selected = themeMode == ThemeMode.LIGHT,
            ) { settings.setThemeMode(ThemeMode.LIGHT) }
            ThemeModeRow(
                label = stringResource(R.string.theme_dark),
                selected = themeMode == ThemeMode.DARK,
            ) { settings.setThemeMode(ThemeMode.DARK) }

            HorizontalDivider(Modifier.padding(vertical = 16.dp))

            SettingsHeader(stringResource(R.string.settings_defaults))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { currencyDialogOpen = true }
                    .padding(vertical = 12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(R.string.default_currency),
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = defaultCurrency,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }

            HorizontalDivider(Modifier.padding(vertical = 16.dp))

            SettingsHeader(stringResource(R.string.settings_data))
            OutlinedButton(
                onClick = {
                    scope.launch {
                        val file = exportRepository.backupJson()
                        if (file != null) {
                            exportRepository.shareFile(file, "application/json")
                        } else {
                            snackbarHostState.showSnackbar(backupFailedMessage)
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
            ) {
                Text(stringResource(R.string.backup_button))
            }
            OutlinedButton(
                onClick = { restoreLauncher.launch(arrayOf("application/json")) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
            ) {
                Text(stringResource(R.string.restore_button))
            }

            HorizontalDivider(Modifier.padding(vertical = 16.dp))

            SettingsHeader(stringResource(R.string.settings_about))
            Text(
                text = stringResource(R.string.about_version, BuildConfig.VERSION_NAME),
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.about_tagline),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(32.dp))
        }
    }

    if (currencyDialogOpen) {
        AlertDialog(
            onDismissRequest = { currencyDialogOpen = false },
            title = { Text(stringResource(R.string.default_currency)) },
            text = {
                Column {
                    CURRENCY_LIST.forEach { currency ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    settings.setDefaultCurrency(currency.code)
                                    currencyDialogOpen = false
                                }
                                .padding(vertical = 10.dp),
                        ) {
                            Text(
                                text = currency.label(),
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.weight(1f),
                            )
                            if (currency.code == defaultCurrency) {
                                Text(
                                    text = stringResource(R.string.action_ok),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { currencyDialogOpen = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun SettingsHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(vertical = 8.dp),
    )
}

@Composable
private fun ThemeModeRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Spacer(Modifier.width(4.dp))
        Text(text = label, style = MaterialTheme.typography.bodyLarge)
    }
}
