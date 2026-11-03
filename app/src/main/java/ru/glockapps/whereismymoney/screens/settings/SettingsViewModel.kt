package ru.glockapps.whereismymoney.screens.settings

import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import ru.glockapps.whereismymoney.common.ext.restartApplication
import ru.glockapps.whereismymoney.common.snackbar.SnackbarManager
import ru.glockapps.whereismymoney.common.snackbar.SnackbarMessage
import ru.glockapps.whereismymoney.main.WhereIsMyMoneyViewModel
import ru.glockapps.whereismymoney.model.database.AppDatabase
import ru.glockapps.whereismymoney.model.database.entities.Settings
import ru.glockapps.whereismymoney.model.rest_api.FxRatesApi
import ru.glockapps.whereismymoney.model.services.modules.DatabaseService
import java.time.LocalDate
import javax.inject.Inject
import ru.glockapps.whereismymoney.R.string as AppText

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val appDatabase: AppDatabase,
    private val fxRatesApi: FxRatesApi,
) : WhereIsMyMoneyViewModel(appDatabase) {

    private val settingsDao = appDatabase.settingsDao()

    /** Changing the currency again cancels the previous change, so the last selected one wins */
    private var defaultCurrencyJob: Job? = null

    val state = settingsDao.selectSettings()
        // Settings row may not exist yet right after the very first start
        .map { settings: Settings? -> SettingsState(settings = settings ?: Settings()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SettingsState())

    fun onEvent(event: SettingsEvent) {
        when (event) {
            is SettingsEvent.SetDefaultCurrency -> {
                defaultCurrencyJob?.cancel()
                defaultCurrencyJob = launchCatching {
                    val settings = settingsDao.selectSettingsOnce()
                    if (settings.defaultCurrency == event.currency) return@launchCatching

                    settingsDao.update(settings.copy(defaultCurrency = event.currency))
                    // Totals are converted with rates of the default currency, so they are requested again
                    downloadFxRates(LocalDate.now().minusDays(1), event.currency, fxRatesApi)
                    SnackbarManager.showMessage(AppText.settings_fx_rates_updated)
                }
            }

            is SettingsEvent.BackupDatabase -> {
                val roomBackup = event.roomBackup
                val appContext = event.appContext

                // Library copies only the main database file, so pending WAL changes must be written into it first
                DatabaseService.checkpoint(appDatabase)

                roomBackup.onCompleteListener { success, message, exitCode ->
                    if (success) {
                        appContext.restartApplication()
                    } else {
                        SnackbarManager.showMessage(
                            SnackbarMessage.StringSnackbar("Unable to backup db. Code: $exitCode Error: $message"),
                        )
                    }
                }.backup()
            }

            is SettingsEvent.RestoreDatabase -> {
                val roomBackup = event.roomBackup
                val appContext = event.appContext

                roomBackup.onCompleteListener { success, message, exitCode ->
                    if (success) {
                        // Journal of the replaced database would otherwise be applied on top of the restored file
                        DatabaseService.deleteJournalFiles(appContext)
                        appContext.restartApplication()
                    } else {
                        SnackbarManager.showMessage(
                            SnackbarMessage.StringSnackbar("Unable to restore db. Code: $exitCode Error: $message"),
                        )
                    }
                }.restore()
            }
        }
    }
}
