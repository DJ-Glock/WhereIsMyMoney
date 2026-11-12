package ru.glockapps.whereismymoney.screens.settings

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.glockapps.whereismymoney.model.database.entities.FxRate
import ru.glockapps.whereismymoney.model.database.entities.FxRateOverride
import ru.glockapps.whereismymoney.model.database.entities.Transaction
import ru.glockapps.whereismymoney.model.rest_api.FxRatesApi
import ru.glockapps.whereismymoney.testing.DatabaseTest
import java.time.LocalDate
import java.util.Currency
import ru.glockapps.whereismymoney.R.string as AppText

class SettingsViewModelTest : DatabaseTest() {

    private val usd = Currency.getInstance("USD")
    private val eur = Currency.getInstance("EUR")
    private val rsd = Currency.getInstance("RSD")
    private val gbp = Currency.getInstance("GBP")

    private val failingApi = object : FxRatesApi {
        override suspend fun getRates(date: LocalDate, baseCcySymbol: String): Map<String, Double> =
            throw Error("Failed to get data from FXRates API: 404")
    }

    private lateinit var viewModel: SettingsViewModel

    private fun TestScope.createViewModel(fxRatesApi: FxRatesApi = failingApi) {
        viewModel = SettingsViewModel(db, fxRatesApi)
        keepCollecting(viewModel.state)
    }

    private fun send(vararg events: SettingsEvent) = events.forEach(viewModel::onEvent)

    private fun TestScope.addOverride(base: Currency, target: Currency, rate: String) {
        send(
            SettingsEvent.AddFxRateOverride,
            SettingsEvent.SetFxRateOverrideBase(base),
            SettingsEvent.SetFxRateOverrideTarget(target),
            SettingsEvent.SetFxRateOverrideRate(rate),
            SettingsEvent.SaveFxRateOverride,
        )
        advanceUntilIdle()
    }

    private suspend fun overrides(): Map<Pair<String, String>, Double> =
        db.fxRateOverrideDao().selectAllOnce()
            .associate { (it.baseCcy.currencyCode to it.targetCcy.currencyCode) to it.rate }

    private suspend fun override(base: Currency, target: Currency): FxRateOverride =
        db.fxRateOverrideDao().selectAllOnce().single { it.baseCcy == base && it.targetCcy == target }

    private suspend fun defaultCurrencyCode() = db.settingsDao().selectSettingsOnce().defaultCurrency.currencyCode

    // region Default currency

    @Test
    fun `default currency is changed when its rates are loaded`() = dbTest {
        createViewModel(
            object : FxRatesApi {
                override suspend fun getRates(date: LocalDate, baseCcySymbol: String) = mapOf("EUR" to 0.9)
            }
        )

        send(SettingsEvent.SetDefaultCurrency(usd))
        advanceUntilIdle()

        assertEquals("USD", defaultCurrencyCode())
        assertEquals(AppText.settings_fx_rates_updated, lastSnackbarResource())
        val rate = db.fxRateDao().getFxRatesForDate(LocalDate.now().minusDays(1))
            .single { it.baseCcy == usd }
        assertEquals(0.9, rate.rate, 0.0)
    }

    @Test
    fun `default currency is kept when its rates can't be loaded`() = dbTest {
        insertAccount(id = 1, currency = eur)
        createViewModel()

        send(SettingsEvent.SetDefaultCurrency(usd))
        advanceUntilIdle()

        assertEquals("EUR", defaultCurrencyCode())
        assertEquals(AppText.settings_fx_rates_failed, lastSnackbarResource())
    }

    @Test
    fun `default currency is changed with manual rates when its rates can't be loaded`() = dbTest {
        insertAccount(id = 1, currency = eur)
        insertAccount(id = 2, currency = usd)
        createViewModel()
        addOverride(eur, usd, "1.1")

        send(SettingsEvent.SetDefaultCurrency(usd))
        advanceUntilIdle()

        assertEquals("USD", defaultCurrencyCode())
        assertEquals(AppText.settings_fx_rates_overrides_used, lastSnackbarResource())
    }

    @Test
    fun `default currency is kept when manual rates don't cover all account currencies`() = dbTest {
        insertAccount(id = 1, currency = eur)
        insertAccount(id = 2, currency = gbp)
        createViewModel()
        addOverride(eur, usd, "1.1")

        send(SettingsEvent.SetDefaultCurrency(usd))
        advanceUntilIdle()

        assertEquals("EUR", defaultCurrencyCode())
        assertEquals(AppText.settings_fx_rates_failed, lastSnackbarResource())
    }

    // endregion

    // region Manual rates

    @Test
    fun `adding a manual rate stores it with the inverse rate`() = dbTest {
        createViewModel()

        addOverride(usd, eur, "0,8")

        assertEquals(mapOf(("USD" to "EUR") to 0.8, ("EUR" to "USD") to 1.25), overrides())
        assertNull(viewModel.state.value.fxRateOverrideDraft)
    }

    @Test
    fun `manual rate has at most eight decimals`() = dbTest {
        createViewModel()
        send(SettingsEvent.AddFxRateOverride, SettingsEvent.SetFxRateOverrideRate("0,12345678"))
        send(SettingsEvent.SetFxRateOverrideRate("0,123456789"))
        advanceUntilIdle()
        assertEquals("0,12345678", viewModel.state.value.fxRateOverrideDraft?.rate)

        addOverride(usd, eur, "3")

        assertEquals(mapOf(("USD" to "EUR") to 3.0, ("EUR" to "USD") to 0.33333333), overrides())
    }

    @Test
    fun `manual rate of an existing pair is not added again`() = dbTest {
        createViewModel()
        addOverride(usd, eur, "0.8")

        addOverride(usd, eur, "0.7")
        assertEquals(AppText.settings_fx_override_duplicate, lastSnackbarResource())
        addOverride(eur, usd, "1.3")
        assertEquals(AppText.settings_fx_override_duplicate, lastSnackbarResource())

        assertEquals(mapOf(("USD" to "EUR") to 0.8, ("EUR" to "USD") to 1.25), overrides())
    }

    @Test
    fun `manual rate needs two different currencies and a positive rate`() = dbTest {
        createViewModel()

        addOverride(usd, usd, "1")
        assertEquals(AppText.settings_fx_override_same_currency, lastSnackbarResource())
        addOverride(usd, eur, "0")
        assertEquals(AppText.settings_fx_override_invalid_rate, lastSnackbarResource())
        addOverride(usd, eur, "-")
        assertEquals(AppText.settings_fx_override_invalid_rate, lastSnackbarResource())

        assertTrue(overrides().isEmpty())
    }

    @Test
    fun `editing a manual rate updates the inverse rate too`() = dbTest {
        createViewModel()
        addOverride(usd, eur, "0.8")

        send(
            SettingsEvent.EditFxRateOverride(override(eur, usd)),
            SettingsEvent.SetFxRateOverrideRate("2"),
            SettingsEvent.SaveFxRateOverride,
        )
        advanceUntilIdle()

        assertEquals(mapOf(("EUR" to "USD") to 2.0, ("USD" to "EUR") to 0.5), overrides())
    }

    @Test
    fun `editing only the rate keeps the currencies and updates the inverse rate`() = dbTest {
        createViewModel()
        addOverride(usd, eur, "0.8")

        send(SettingsEvent.EditFxRateOverride(override(usd, eur), rateOnly = true))
        advanceUntilIdle()
        assertTrue(viewModel.state.value.fxRateOverrideDraft!!.rateOnly)
        send(SettingsEvent.SetFxRateOverrideRate("0,5"), SettingsEvent.SaveFxRateOverride)
        advanceUntilIdle()

        assertEquals(mapOf(("USD" to "EUR") to 0.5, ("EUR" to "USD") to 2.0), overrides())
        assertNull(viewModel.state.value.fxRateOverrideDraft)
    }

    @Test
    fun `editing the currencies of a manual rate replaces the pair`() = dbTest {
        createViewModel()
        addOverride(usd, eur, "0.8")

        send(
            SettingsEvent.EditFxRateOverride(override(usd, eur)),
            SettingsEvent.SetFxRateOverrideTarget(rsd),
            SettingsEvent.SetFxRateOverrideRate("100"),
            SettingsEvent.SaveFxRateOverride,
        )
        advanceUntilIdle()

        assertEquals(mapOf(("USD" to "RSD") to 100.0, ("RSD" to "USD") to 0.01), overrides())
    }

    @Test
    fun `removing a manual rate removes the inverse rate too`() = dbTest {
        createViewModel()
        addOverride(usd, eur, "0.8")
        addOverride(usd, rsd, "100")

        send(SettingsEvent.DeleteFxRateOverride(override(eur, usd)))
        advanceUntilIdle()

        assertEquals(mapOf(("USD" to "RSD") to 100.0, ("RSD" to "USD") to 0.01), overrides())
    }

    // endregion

    // region Rates used in calculations

    @Test
    fun `latest rates use manual rates instead of downloaded ones`() = dbTest {
        db.fxRateDao().insert(
            listOf(
                FxRate(baseCcy = usd, targetCcy = eur, rate = 0.95),
                FxRate(baseCcy = gbp, targetCcy = eur, rate = 1.2),
            )
        )
        createViewModel()
        addOverride(usd, eur, "0.8")

        val rates = db.fxRateDao().getLatestFxRates().first()
            .associate { (it.baseCcy.currencyCode to it.targetCcy.currencyCode) to it.rate }

        assertEquals(mapOf(("USD" to "EUR") to 0.8, ("EUR" to "USD") to 1.25, ("GBP" to "EUR") to 1.2), rates)
    }

    @Test
    fun `statistics use manual rates instead of downloaded ones`() = dbTest {
        insertAccount(id = 1, currency = usd)
        insertCategory(id = 10)
        insertTransaction(
            Transaction(id = 1, accountId = 1, categoryId = 10, sourceAmount = 100.0, sourceCurrency = usd)
        )
        db.fxRateDao().insert(FxRate(baseCcy = usd, targetCcy = eur, rate = 0.95))
        createViewModel()
        addOverride(usd, eur, "0.5")

        val today = LocalDate.now()
        val summary = db.categoryDao().selectParentCategoriesWithSummary(today, today, includeArchived = false).first()

        assertEquals(50.0, summary.values.single(), 0.001)
    }

    // endregion
}
