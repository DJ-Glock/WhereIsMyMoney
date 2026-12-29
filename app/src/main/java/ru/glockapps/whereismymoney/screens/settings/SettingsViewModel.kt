package ru.glockapps.whereismymoney.screens.settings

import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import ru.glockapps.whereismymoney.common.ext.fractionLength
import ru.glockapps.whereismymoney.common.ext.inverseRate
import ru.glockapps.whereismymoney.common.ext.isEqualTo
import ru.glockapps.whereismymoney.common.ext.isPositive
import ru.glockapps.whereismymoney.common.ext.isZero
import ru.glockapps.whereismymoney.common.ext.restartApplication
import ru.glockapps.whereismymoney.common.ext.round
import ru.glockapps.whereismymoney.common.ext.toFxRateString
import ru.glockapps.whereismymoney.common.ext.toPlainDecimalOrNull
import ru.glockapps.whereismymoney.common.models.currency.PriceFormatter
import ru.glockapps.whereismymoney.common.models.currency.PriceFormatter.FX_RATE_MAX_DECIMALS
import ru.glockapps.whereismymoney.common.snackbar.SnackbarManager
import ru.glockapps.whereismymoney.main.WhereIsMyMoneyViewModel
import ru.glockapps.whereismymoney.model.api.FxRatesApi
import ru.glockapps.whereismymoney.model.database.AppDatabase
import ru.glockapps.whereismymoney.model.database.DatabaseRestore
import ru.glockapps.whereismymoney.model.database.entities.FxRateOverride
import ru.glockapps.whereismymoney.model.services.modules.DatabaseService
import java.time.LocalDate
import java.util.Currency
import javax.inject.Inject
import ru.glockapps.whereismymoney.R.string as AppText

@HiltViewModel
class SettingsViewModel @Inject constructor(private val appDatabase: AppDatabase, private val fxRatesApi: FxRatesApi) :
    WhereIsMyMoneyViewModel(appDatabase) {

    private val restoring = MutableStateFlow(false)
    val isRestoring = restoring.asStateFlow()

    private val settingsDao = appDatabase.settingsDao()
    private val fxRateOverrideDao = appDatabase.fxRateOverrideDao()

    /** Changing the currency again cancels the previous change, so the last selected one wins */
    private var defaultCurrencyJob: Job? = null

    private val fxRateOverrideDraft = MutableStateFlow<FxRateOverrideDraft?>(null)

    val state = combine(
        settingsDao.selectSettings(),
        fxRateOverrideDao.selectAll(),
        fxRateOverrideDraft,
    ) { settings, overrides, draft ->
        SettingsState(settings = settings, fxRateOverrides = overrides, fxRateOverrideDraft = draft)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SettingsState())

    fun onEvent(event: SettingsEvent) {
        when (event) {
            is SettingsEvent.SetDefaultCurrency -> {
                defaultCurrencyJob?.cancel()
                defaultCurrencyJob = launchCatching {
                    val current = settingsDao.selectSettingsOnce()
                    if (current.defaultCurrency == event.currency) return@launchCatching
                    if (!current.loadFxRates) {
                        if (overridesCoverAccounts(event.currency, allowNoConversion = true)) {
                            settingsDao.updateDefaultCurrency(event.currency)
                        } else {
                            SnackbarManager.showMessage(AppText.settings_fx_manual_rates_required)
                        }
                        return@launchCatching
                    }

                    val date = LocalDate.now().minusDays(1)
                    val rates = try {
                        downloadFxRates(date, event.currency, fxRatesApi)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Throwable) {
                        null
                    }

                    if (rates == null && !overridesCoverAccounts(event.currency)) {
                        SnackbarManager.showMessage(AppText.settings_fx_rates_failed)
                        return@launchCatching
                    }

                    val changed = appDatabase.withTransaction {
                        if (!settingsDao.selectSettingsOnce().loadFxRates) return@withTransaction false
                        if (rates != null) {
                            val dao = appDatabase.fxRateDao()
                            dao.deleteForDate(date)
                            dao.insert(rates)
                        }
                        settingsDao.updateDefaultCurrency(event.currency)
                        true
                    }
                    if (changed) {
                        SnackbarManager.showMessage(
                            if (rates == null) AppText.settings_fx_rates_overrides_used else AppText.settings_fx_rates_updated,
                        )
                    }
                }
            }

            is SettingsEvent.BackupDatabase -> launchOnce(DATABASE_ACTION) {
                // The backup library copies only the main file. A busy WAL must abort the backup.
                val ready = try {
                    withContext(Dispatchers.IO) { DatabaseService.checkpoint(appDatabase) }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    false
                }
                if (!ready) {
                    SnackbarManager.showMessage(AppText.settings_backup_failed)
                    return@launchOnce
                }
                event.roomBackup.onCompleteListener { success, _, _ ->
                    if (success) {
                        event.appContext.restartApplication()
                    } else {
                        SnackbarManager.showMessage(AppText.settings_backup_failed)
                    }
                }.backup()
            }

            is SettingsEvent.RestoreDatabase -> launchOnce(DATABASE_ACTION) {
                val context = event.appContext
                restoring.value = true
                try {
                    DatabaseRestore.restore(
                        context,
                        openInput = { requireNotNull(context.contentResolver.openInputStream(event.uri)) },
                        restart = { withContext(Dispatchers.Main.immediate) { context.restartApplication() } },
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (_: DatabaseRestore.UnsupportedVersion) {
                    SnackbarManager.showMessage(AppText.settings_backup_unsupported_version)
                } catch (_: Exception) {
                    SnackbarManager.showMessage(AppText.settings_restore_failed)
                } finally {
                    restoring.value = false
                }
            }

            is SettingsEvent.SetLoadFxRates -> launchCatching { settingsDao.updateLoadFxRates(event.enabled) }

            SettingsEvent.AddFxRateOverride -> {
                val targetCcy = state.value.settings.defaultCurrency
                val baseCcy = PriceFormatter.currencyCodeDropdownList()
                    .map { it.value as Currency }
                    .first { it != targetCcy }
                fxRateOverrideDraft.value = FxRateOverrideDraft(baseCcy = baseCcy, targetCcy = targetCcy)
            }

            is SettingsEvent.EditFxRateOverride -> {
                val override = event.override
                fxRateOverrideDraft.value = FxRateOverrideDraft(
                    id = override.id,
                    baseCcy = override.baseCcy,
                    targetCcy = override.targetCcy,
                    rate = override.rate.toFxRateString(),
                    rateOnly = event.rateOnly,
                )
            }

            is SettingsEvent.SetFxRateOverrideBase -> fxRateOverrideDraft.update { it?.copy(baseCcy = event.currency) }

            is SettingsEvent.SetFxRateOverrideTarget ->
                fxRateOverrideDraft.update { it?.copy(targetCcy = event.currency) }

            is SettingsEvent.SetFxRateOverrideRate -> {
                if (event.rate.fractionLength() <= FX_RATE_MAX_DECIMALS) {
                    fxRateOverrideDraft.update { it?.copy(rate = event.rate) }
                }
            }

            SettingsEvent.CancelFxRateOverride -> fxRateOverrideDraft.value = null

            SettingsEvent.SaveFxRateOverride -> fxRateOverrideDraft.value?.let(::saveFxRateOverride)

            is SettingsEvent.DeleteFxRateOverride -> {
                val override = event.override
                if (fxRateOverrideDraft.value?.id == override.id) fxRateOverrideDraft.value = null
                launchCatching { fxRateOverrideDao.deletePair(override.baseCcy, override.targetCcy) }
            }
        }
    }

    private fun saveFxRateOverride(draft: FxRateOverrideDraft) {
        val rate = draft.rate.toPlainDecimalOrNull()?.round(FX_RATE_MAX_DECIMALS)
        when {
            draft.baseCcy == draft.targetCcy -> SnackbarManager.showMessage(AppText.settings_fx_override_same_currency)

            rate == null || !rate.isPositive() ->
                SnackbarManager.showMessage(AppText.settings_fx_override_invalid_rate)

            else -> launchOnce(SAVE_FX_RATE_OVERRIDE_ACTION) {
                val original = draft.id?.let { fxRateOverrideDao.selectByIdOnce(it) }
                // The reciprocal of an already rounded inverse may differ from the original quote.
                if (original != null && original.baseCcy == draft.baseCcy &&
                    original.targetCcy == draft.targetCcy && original.rate.isEqualTo(rate)
                ) {
                    fxRateOverrideDraft.value = null
                    return@launchOnce
                }
                val inverse = rate.inverseRate()
                if (inverse.isZero()) {
                    SnackbarManager.showMessage(AppText.settings_fx_override_invalid_rate)
                    return@launchOnce
                }
                val replacedPairs = original
                    ?.let { setOf(it.baseCcy to it.targetCcy, it.targetCcy to it.baseCcy) }
                    .orEmpty()
                val duplicate = (draft.baseCcy to draft.targetCcy) !in replacedPairs && (
                    fxRateOverrideDao.exists(draft.baseCcy, draft.targetCcy) ||
                        fxRateOverrideDao.exists(draft.targetCcy, draft.baseCcy)
                    )

                if (duplicate) {
                    SnackbarManager.showMessage(AppText.settings_fx_override_duplicate)
                    return@launchOnce
                }

                appDatabase.withTransaction {
                    original?.let { fxRateOverrideDao.deletePair(it.baseCcy, it.targetCcy) }
                    fxRateOverrideDao.insert(
                        listOf(
                            FxRateOverride(baseCcy = draft.baseCcy, targetCcy = draft.targetCcy, rate = rate),
                            FxRateOverride(
                                baseCcy = draft.targetCcy,
                                targetCcy = draft.baseCcy,
                                rate = inverse,
                            ),
                        ),
                    )
                }
                fxRateOverrideDraft.value = null
            }
        }
    }

    /** Every account currency has a manual rate to [currency], so totals don't need downloaded rates */
    private suspend fun overridesCoverAccounts(currency: Currency, allowNoConversion: Boolean = false): Boolean {
        val overrides = fxRateOverrideDao.selectAllOnce()
        val requiredCurrencies = appDatabase.accountDao().selectAllAccounts().first()
            .map { it.currency }
            .filter { it != currency }
            .distinct()
        if (requiredCurrencies.isEmpty()) return allowNoConversion
        return requiredCurrencies.all { accountCcy ->
            overrides.any { it.baseCcy == accountCcy && it.targetCcy == currency && it.rate.isPositive() }
        }
    }

    private companion object {
        const val DATABASE_ACTION = "databaseBackupOrRestore"
        const val SAVE_FX_RATE_OVERRIDE_ACTION = "saveFxRateOverride"
    }
}
