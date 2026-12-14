package ru.glockapps.whereismymoney.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.glockapps.whereismymoney.common.ext.round
import ru.glockapps.whereismymoney.common.models.currency.PriceFormatter.FX_RATE_MAX_DECIMALS
import ru.glockapps.whereismymoney.common.snackbar.SnackbarManager
import ru.glockapps.whereismymoney.common.snackbar.SnackbarMessage.Companion.toSnackbarMessage
import ru.glockapps.whereismymoney.model.database.AppDatabase
import ru.glockapps.whereismymoney.model.database.entities.FxRate
import ru.glockapps.whereismymoney.model.enums.settings.MainScreen
import ru.glockapps.whereismymoney.model.api.FXRatesAPIClient
import ru.glockapps.whereismymoney.model.api.FxRatesApi
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Currency
import java.util.logging.Logger
import javax.inject.Inject

@HiltViewModel
open class WhereIsMyMoneyViewModel @Inject constructor(appDatabase: AppDatabase) : ViewModel() {
    private val scheduledTransactionDao = appDatabase.scheduledTransactionDao()
    private val fxRateDao = appDatabase.fxRateDao()
    private val settingsDao = appDatabase.settingsDao()

    private val dateRefreshTrigger = MutableStateFlow(0)

    // Emits current date on start, at every midnight and on every refresh request.
    // Timer alone is not enough: delay doesn't count time while device is sleeping
    @OptIn(ExperimentalCoroutinesApi::class)
    private val today = dateRefreshTrigger
        .flatMapLatest {
            flow {
                while (true) {
                    emit(LocalDate.now())
                    val nextMidnight = LocalDate.now().plusDays(1).atStartOfDay()
                    val millisToMidnight = Duration.between(LocalDateTime.now(), nextMidnight).toMillis()
                    delay(millisToMidnight.coerceAtLeast(0) + 1000)
                }
            }
        }
        .distinctUntilChanged()

    @OptIn(ExperimentalCoroutinesApi::class)
    val scheduledTransactionsForTodayExist = today
        .flatMapLatest { scheduledTransactionDao.scheduledTransactionsDueByDateExist(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    /** Mode of the first tab, null until settings are loaded (avoids flashing the default screen) */
    val mainScreen = settingsDao.selectSettings()
        .map { it.mainScreen }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun setMainScreen(mainScreen: MainScreen) {
        launchCatching { settingsDao.updateMainScreen(mainScreen) }
    }

    /** Re-checks current date, e.g. when app returns to foreground on another day */
    fun refreshDate() {
        dateRefreshTrigger.update { it + 1 }
    }

    fun launchCatching(snackbar: Boolean = true, block: suspend CoroutineScope.() -> Unit) = viewModelScope.launch(
        CoroutineExceptionHandler { _, throwable ->
            if (snackbar) {
                SnackbarManager.showMessage(throwable.toSnackbarMessage())
            }
        },
        block = block,
    )

    /** Keys of the [launchOnce] actions that are still running. Accessed on the main thread only. */
    private val runningActions = mutableSetOf<Any>()

    /**
     * Same as [launchCatching], but ignores the call while an action with the same [key] is still running.
     * Protects against double taps: on a slow device the second tap arrives before the first one is processed.
     */
    fun launchOnce(key: Any, block: suspend CoroutineScope.() -> Unit) {
        if (!runningActions.add(key)) return
        launchCatching {
            try {
                block()
            } finally {
                runningActions.remove(key)
            }
        }
    }

    private val fxRatesApi by lazy { FXRatesAPIClient() }

    fun updateFxRates() = launchOnce(UPDATE_FX_RATES_ACTION) {
        getLatestFxRates()
        removeOldFxRates()
    }

    suspend fun getLatestFxRates() {
        val settings = settingsDao.selectSettingsOnce()
        val baseCurrency = settings.defaultCurrency
        val previousDate = LocalDate.now().minusDays(1)
        logger.info("Getting FX rates for $previousDate")
        val ratesExist = fxRateDao.getFxRatesForDate(previousDate).isNotEmpty()

        if (ratesExist) {
            logger.info("FX rates for $previousDate are already in database.")
        } else {
            logger.info("No rates found for $previousDate, requesting data from FXRates API")
            downloadFxRates(previousDate, baseCurrency, fxRatesApi)
        }
    }

    /**
     * Requests rates of [baseCurrency] for [date] and replaces the rates stored for that date.
     * Inverted rates (other currency -> base) are stored as well.
     */
    suspend fun downloadFxRates(date: LocalDate, baseCurrency: Currency, fxRatesApi: FxRatesApi) {
        val fxRatesData = fxRatesApi.getRates(date, baseCurrency.currencyCode).toMutableMap()
        val fxRates = fxRatesData.mapNotNull {
            try {
                val targetCcy = Currency.getInstance(it.key)
                FxRate(date = date, baseCcy = baseCurrency, targetCcy = targetCcy, rate = it.value)
            } catch (e: Exception) {
                logger.warning("Unable to parse FxRate $it: ${e.localizedMessage}")
                null
            }
        }

        val fxRatesInverted = fxRates.map {
            it.copy(baseCcy = it.targetCcy, targetCcy = it.baseCcy, rate = (1 / it.rate).round(FX_RATE_MAX_DECIMALS))
        }

        val allRates = fxRates.plus(fxRatesInverted)
        logger.info("Received ${allRates.size} FX rates for $date. Saving them to database.")
        // Rates of the previous base currency for this date are replaced
        fxRateDao.delete(fxRateDao.getFxRatesForDate(date))
        fxRateDao.insert(allRates)
    }

    suspend fun removeOldFxRates() {
        val oldDate = LocalDate.now().minusDays(FX_RATES_MAX_STORE_DAYS)
        val oldFxRates = fxRateDao.getFxRatesBeforeDate(oldDate)
        if (oldFxRates.isNotEmpty()) {
            logger.info("Removing ${oldFxRates.size} old FX Rates before $oldDate")
            fxRateDao.delete(oldFxRates)
        }
    }

    @Suppress("Unused")
    companion object {
        private val logger = Logger.getLogger(this::class.java.name)
        private const val FX_RATES_MAX_STORE_DAYS = 90L
        private const val UPDATE_FX_RATES_ACTION = "updateFxRates"
    }
}
