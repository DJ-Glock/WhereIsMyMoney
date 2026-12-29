package ru.glockapps.whereismymoney.screens.settings

import android.annotation.SuppressLint
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import ru.glockapps.whereismymoney.BuildConfig
import ru.glockapps.whereismymoney.common.composable.BasicButton
import ru.glockapps.whereismymoney.common.composable.BasicToolbar
import ru.glockapps.whereismymoney.common.composable.DropdownSelector
import ru.glockapps.whereismymoney.common.models.currency.PriceFormatter
import ru.glockapps.whereismymoney.common.models.impl.CurrencyDropdownListItem
import ru.glockapps.whereismymoney.common.theme.Typography
import ru.glockapps.whereismymoney.common.theme.WhereIsMyMoneyTheme
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Currency
import ru.glockapps.whereismymoney.R.string as AppText

@Composable
@ExperimentalMaterial3Api
fun SettingsScreen(
    onFxRates: () -> Unit,
    onHolidayCalendar: () -> Unit,
    onNotificationImport: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state: SettingsState by viewModel.state.collectAsState()
    val appContext = LocalContext.current.applicationContext
    val progress by viewModel.databaseProgress.collectAsState()
    val selectBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.onEvent(SettingsEvent.RestoreDatabase(uri, appContext))
    }
    progress?.let { message ->
        AlertDialog(
            onDismissRequest = {},
            confirmButton = {},
            icon = { CircularProgressIndicator() },
            text = { Text(stringResource(message)) },
        )
    }

    SettingsScreenContent(
        state = state,
        onEvent = viewModel::onEvent,
        onFxRates = onFxRates,
        onHolidayCalendar = onHolidayCalendar,
        onNotificationImport = onNotificationImport,
        onBackup = rememberBackupAction(viewModel::onEvent),
        onRestore = {
            selectBackup.launch(arrayOf("application/octet-stream", "application/vnd.sqlite3", "application/x-sqlite3"))
        },
    )
}

@Composable
internal fun rememberBackupAction(onEvent: (SettingsEvent.BackupDatabase) -> Unit): () -> Unit {
    val appContext = LocalContext.current.applicationContext
    val createBackup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        if (uri != null) onEvent(SettingsEvent.BackupDatabase(uri, appContext))
    }
    return {
        val timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd-HH_mm_ss"))
        createBackup.launch("where-is-my-money-$timestamp.sqlite3")
    }
}

@SuppressLint("UnusedMaterial3ScaffoldPaddingParameter")
@Composable
@ExperimentalMaterial3Api
fun SettingsScreenContent(
    state: SettingsState,
    onEvent: (SettingsEvent) -> Unit,
    onFxRates: () -> Unit,
    onHolidayCalendar: () -> Unit,
    onNotificationImport: () -> Unit,
    onBackup: () -> Unit,
    onRestore: () -> Unit,
) {
    Scaffold {
        Column(modifier = Modifier.fillMaxSize()) {
            BasicToolbar(title = AppText.settings)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
            ) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    shape = RoundedCornerShape(8.dp),
                ) {
                    val options = remember { PriceFormatter.dropdownCountryList() }
                    DropdownSelector(
                        label = AppText.settings_default_currency,
                        options = options,
                        selection = CurrencyDropdownListItem(state.settings.defaultCurrency),
                        modifier = Modifier.fillMaxWidth(),
                        onNewValue = { onEvent(SettingsEvent.SetDefaultCurrency(it.value as Currency)) },
                    )
                }

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    shape = RoundedCornerShape(8.dp),
                ) {
                    BasicButton(
                        text = AppText.fx_rates,
                        modifier = Modifier.fillMaxWidth().padding(8.dp),
                        action = onFxRates,
                    )
                }

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    shape = RoundedCornerShape(8.dp),
                ) {
                    BasicButton(
                        text = AppText.holiday_calendar,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(8.dp),
                        action = onHolidayCalendar,
                    )
                }

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    shape = RoundedCornerShape(8.dp),
                ) {
                    BasicButton(
                        text = AppText.bank_notifications,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(8.dp),
                        action = onNotificationImport,
                    )
                }

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        BasicButton(text = AppText.settings_backup_database, modifier = Modifier.fillMaxWidth()) {
                            onBackup()
                        }
                        // Red: restore replaces all current data
                        BasicButton(
                            text = AppText.settings_restore_database,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colorScheme.error,
                                contentColor = colorScheme.onError,
                            ),
                        ) {
                            onRestore()
                        }
                    }
                }
            }

            Text(
                text = stringResource(AppText.settings_version, BuildConfig.VERSION_NAME),
                style = Typography.bodySmall,
                color = colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(vertical = 12.dp),
            )
        }
    }
}

@Preview(showBackground = false)
@ExperimentalMaterial3Api
@Composable
fun SettingsScreenPreview() {
    WhereIsMyMoneyTheme(darkTheme = false) {
        SettingsScreenContent(
            state = SettingsState(),
            onEvent = {},
            onFxRates = {},
            onHolidayCalendar = {},
            onNotificationImport = {},
            onBackup = {},
            onRestore = {},
        )
    }
}
