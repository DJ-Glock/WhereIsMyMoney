package ru.glockapps.whereismymoney.screens.settings

import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import org.junit.Assert.assertEquals
import org.junit.Test
import ru.glockapps.whereismymoney.model.rest_api.FxRatesApi
import ru.glockapps.whereismymoney.testing.DatabaseTest
import java.time.LocalDate
import java.util.Currency
import ru.glockapps.whereismymoney.R.string as AppText

class SettingsViewModelTest : DatabaseTest() {

    private val usd = Currency.getInstance("USD")

    private fun TestScope.createViewModel(fxRatesApi: FxRatesApi): SettingsViewModel =
        SettingsViewModel(db, fxRatesApi).also { keepCollecting(it.state) }

    private suspend fun defaultCurrencyCode() = db.settingsDao().selectSettingsOnce().defaultCurrency.currencyCode

    @Test
    fun `default currency is changed when its rates are loaded`() = dbTest {
        val viewModel = createViewModel(
            object : FxRatesApi {
                override suspend fun getRates(date: LocalDate, baseCcySymbol: String) = mapOf("EUR" to 0.9)
            }
        )

        viewModel.onEvent(SettingsEvent.SetDefaultCurrency(usd))
        advanceUntilIdle()

        assertEquals("USD", defaultCurrencyCode())
        assertEquals(AppText.settings_fx_rates_updated, lastSnackbarResource())
        val rate = db.fxRateDao().getFxRatesForDate(LocalDate.now().minusDays(1))
            .single { it.baseCcy == usd }
        assertEquals(0.9, rate.rate, 0.0)
    }

    @Test
    fun `default currency is kept when its rates can't be loaded`() = dbTest {
        val viewModel = createViewModel(
            object : FxRatesApi {
                override suspend fun getRates(date: LocalDate, baseCcySymbol: String): Map<String, Double> =
                    throw Error("Failed to get data from FXRates API: 404")
            }
        )

        viewModel.onEvent(SettingsEvent.SetDefaultCurrency(usd))
        advanceUntilIdle()

        assertEquals("EUR", defaultCurrencyCode())
        assertEquals(AppText.settings_fx_rates_failed, lastSnackbarResource())
    }
}
