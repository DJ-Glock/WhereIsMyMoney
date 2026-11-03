package ru.glockapps.whereismymoney.screens.settings

import android.annotation.SuppressLint
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import de.raphaelebner.roomdatabasebackup.core.RoomBackup
import ru.glockapps.whereismymoney.common.composable.BasicButton
import ru.glockapps.whereismymoney.common.composable.BasicToolbar
import ru.glockapps.whereismymoney.common.composable.DropdownSelector
import ru.glockapps.whereismymoney.common.models.currency.PriceFormatter
import ru.glockapps.whereismymoney.common.models.impl.CurrencyDropdownListItem
import ru.glockapps.whereismymoney.common.theme.WhereIsMyMoneyTheme
import java.util.Currency
import ru.glockapps.whereismymoney.R.string as AppText

@Composable
@ExperimentalMaterial3Api
fun SettingsScreen(
    roomBackup: RoomBackup,
    appContext: Context,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state: SettingsState by viewModel.state.collectAsState()

    SettingsScreenContent(
        state = state,
        onEvent = viewModel::onEvent,
        onBackup = { viewModel.onEvent(SettingsEvent.BackupDatabase(roomBackup, appContext)) },
        onRestore = { viewModel.onEvent(SettingsEvent.RestoreDatabase(roomBackup, appContext)) },
    )
}

@SuppressLint("UnusedMaterial3ScaffoldPaddingParameter")
@Composable
@ExperimentalMaterial3Api
fun SettingsScreenContent(
    state: SettingsState,
    onEvent: (SettingsEvent) -> Unit,
    onBackup: () -> Unit,
    onRestore: () -> Unit,
) {
    Scaffold {
        Column(modifier = Modifier.fillMaxSize()) {
            BasicToolbar(title = AppText.settings)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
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
        }
    }
}

@Preview(showBackground = false)
@ExperimentalMaterial3Api
@Composable
fun SettingsScreenPreview() {
    WhereIsMyMoneyTheme(darkTheme = false) {
        SettingsScreenContent(state = SettingsState(), onEvent = {}, onBackup = {}, onRestore = {})
    }
}
