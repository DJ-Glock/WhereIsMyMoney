package ru.glockapps.whereismymoney.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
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
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.glockapps.whereismymoney.common.ext.inverseRate
import ru.glockapps.whereismymoney.common.ext.isPositive
import ru.glockapps.whereismymoney.common.ext.isZero
import ru.glockapps.whereismymoney.common.models.currency.PriceFormatter
import ru.glockapps.whereismymoney.common.snackbar.SnackbarManager
import ru.glockapps.whereismymoney.common.snackbar.SnackbarMessage.Companion.toSnackbarMessage
import ru.glockapps.whereismymoney.model.api.FXRatesAPIClient
import ru.glockapps.whereismymoney.model.api.FxRatesApi
import ru.glockapps.whereismymoney.model.api.isBoundedApiRate
import ru.glockapps.whereismymoney.model.database.AppDatabase
import ru.glockapps.whereismymoney.model.database.entities.FxRate
import ru.glockapps.whereismymoney.model.enums.settings.MainScreen
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Currency
import java.util.logging.Logger
import javax.inject.Inject

@HiltViewModel
open class WhereIsMyMoneyViewModel @Inject constructor(private val appDatabase: AppDatabase) : ViewModel() {
    private val scheduledTransactionDao = appDatabase.scheduledTransactionDao()
    private val fxRateDao = appDatabase.fxRateDao()
    private val settingsDao = appDatabase.settingsDao()

    private val dateRefreshTrigger = MutableStateFlow(0)

    // Emits current date on start, at every midnight and on every refresh request.
    // Timer alone is not enough: delay doesn't count time while device is sleeping
    @OptIn(ExperimentalCoroutinesApi::class)
    protected val today = dateRefreshTrigger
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
        // The root UI always collects this flow, so amounts follow every change of the main currency
        .onEach { PriceFormatter.setMainCurrency(it.defaultCurrency.currencyCode) }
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

    internal suspend fun getLatestFxRates(api: FxRatesApi? = null) {
        val settings = settingsDao.selectSettingsOnce()
        if (!settings.loadFxRates) return
        val base = settings.defaultCurrency
        val date = LocalDate.now().minusDays(1)
        if (fxRateDao.hasRates(date, base)) return

        val rates = downloadFxRates(date, base, api ?: fxRatesApi)
        appDatabase.withTransaction {
            // The user may have disabled downloads or changed currency while the request was in flight.
            val current = settingsDao.selectSettingsOnce()
            if (!current.loadFxRates || current.defaultCurrency != base || fxRateDao.hasRates(date, base)) {
                return@withTransaction
            }
            fxRateDao.deleteForDate(date)
            fxRateDao.insert(rates)
        }
    }

    /** Fetch and validate before opening the write transaction. */
    protected suspend fun downloadFxRates(date: LocalDate, baseCurrency: Currency, api: FxRatesApi): List<FxRate> {
        val rates = buildList {
            for ((code, value) in api.getRates(date, baseCurrency.currencyCode)) {
                if (!value.isPositive() || !value.isBoundedApiRate()) continue
                val target = try {
                    Currency.getInstance(code)
                } catch (_: IllegalArgumentException) {
                    logger.warning("Ignoring unknown currency $code")
                    continue
                }
                if (target == baseCurrency) continue
                val inverse = value.inverseRate()
                if (inverse.isZero()) continue
                add(FxRate(date = date, baseCcy = baseCurrency, targetCcy = target, rate = value))
                add(FxRate(date = date, baseCcy = target, targetCcy = baseCurrency, rate = inverse))
            }
        }
        check(rates.isNotEmpty()) { "No usable exchange rates for $baseCurrency on $date" }
        return rates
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
