package ru.glockapps.whereismymoney.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ru.glockapps.whereismymoney.common.ext.round
import ru.glockapps.whereismymoney.common.snackbar.SnackbarManager
import ru.glockapps.whereismymoney.common.snackbar.SnackbarMessage.Companion.toSnackbarMessage
import ru.glockapps.whereismymoney.model.database.AppDatabase
import ru.glockapps.whereismymoney.model.database.entities.FxRate
import ru.glockapps.whereismymoney.model.rest_api.FXRatesAPIClient
import java.time.LocalDate
import java.util.Currency
import java.util.logging.Logger
import javax.inject.Inject

@HiltViewModel
open class WhereIsMyMoneyViewModel @Inject constructor(appDatabase: AppDatabase) : ViewModel() {
    private val scheduledTransactionDao = appDatabase.scheduledTransactionDao()
    private val fxRateDao = appDatabase.fxRateDao()
    private val settingsDao = appDatabase.settingsDao()

    val scheduledTransactionsForTodayExist = scheduledTransactionDao.scheduledTransactionsForTodayExist()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    fun launchCatching(snackbar: Boolean = true, block: suspend CoroutineScope.() -> Unit) = viewModelScope.launch(
        CoroutineExceptionHandler { _, throwable ->
            if (snackbar) {
                SnackbarManager.showMessage(throwable.toSnackbarMessage())
            }
        },
        block = block,
    )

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
            val fxRatesData = FXRatesAPIClient().getRates(previousDate, baseCurrency.currencyCode).toMutableMap()
            // Workaround for RUB
            fxRatesData["RUB"] = 90.0

            val fxRates = fxRatesData.map {
                val targetCcy = Currency.getInstance(it.key)
                FxRate(date = previousDate, baseCcy = baseCurrency, targetCcy = targetCcy, rate = it.value)
            }

            val fxRatesInverted = fxRates.map {
                val invertedRate = (1 / it.rate).round(4)
                it.copy(baseCcy = it.targetCcy, targetCcy = it.baseCcy, rate = invertedRate)
            }

            val allRates = fxRates.plus(fxRatesInverted)
            logger.info("Received ${allRates.size} FX rates for $previousDate. Saving them to database.")
            fxRateDao.insert(allRates)
        }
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
    }
}
