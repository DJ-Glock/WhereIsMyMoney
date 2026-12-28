package ru.glockapps.whereismymoney.screens.settings

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.glockapps.whereismymoney.model.api.FxRatesApi
import ru.glockapps.whereismymoney.model.database.entities.FxRate
import ru.glockapps.whereismymoney.model.database.entities.FxRateOverride
import ru.glockapps.whereismymoney.model.database.entities.Transaction
import ru.glockapps.whereismymoney.testing.DatabaseTest
import ru.glockapps.whereismymoney.testing.assertDecimalMapsEqual
import ru.glockapps.whereismymoney.testing.assertDecimalsEqual
import java.math.BigDecimal
import java.time.LocalDate
import java.util.Currency
import ru.glockapps.whereismymoney.R.string as AppText

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest : DatabaseTest() {

    private val usd = Currency.getInstance("USD")
    private val eur = Currency.getInstance("EUR")
    private val rsd = Currency.getInstance("RSD")
    private val gbp = Currency.getInstance("GBP")

    private val failingApi = object : FxRatesApi {
        override suspend fun getRates(date: LocalDate, baseCcySymbol: String): Map<String, BigDecimal> =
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

    private suspend fun overrides(): Map<Pair<String, String>, BigDecimal> = db.fxRateOverrideDao().selectAllOnce()
        .associate { (it.baseCcy.currencyCode to it.targetCcy.currencyCode) to it.rate }

    private suspend fun override(base: Currency, target: Currency): FxRateOverride =
        db.fxRateOverrideDao().selectAllOnce().single { it.baseCcy == base && it.targetCcy == target }

    private suspend fun defaultCurrencyCode() = db.settingsDao().selectSettingsOnce().defaultCurrency.currencyCode

    private fun apiReturning(vararg quotes: Pair<String, BigDecimal>) = object : FxRatesApi {
        override suspend fun getRates(date: LocalDate, baseCcySymbol: String) = mapOf(*quotes)
    }

    private class DelayedRates(private val quotes: Map<String, BigDecimal>) : FxRatesApi {
        val started = CompletableDeferred<Unit>()
        val resume = CompletableDeferred<Unit>()

        override suspend fun getRates(date: LocalDate, baseCcySymbol: String): Map<String, BigDecimal> {
            started.complete(Unit)
            resume.await()
            return quotes
        }
    }

    @Test
    fun `daily rates default to enabled and the persisted switch gates both API entry points`() = dbTest {
        var requests = 0
        val api = object : FxRatesApi {
            override suspend fun getRates(date: LocalDate, baseCcySymbol: String): Map<String, BigDecimal> {
                requests++
                return mapOf("EUR" to BigDecimal("0.8"))
            }
        }
        insertAccount(id = 1, currency = eur)
        createViewModel(api)
        assertTrue(db.settingsDao().selectSettingsOnce().loadFxRates)

        send(SettingsEvent.SetLoadFxRates(false))
        advanceUntilIdle()
        assertEquals(false, viewModel.state.value.settings.loadFxRates)
        val otherScreen = SettingsViewModel(db, api)
        otherScreen.getLatestFxRates(api)
        otherScreen.onEvent(SettingsEvent.SetDefaultCurrency(usd))
        advanceUntilIdle()
        assertEquals(0, requests)
        assertEquals("EUR", defaultCurrencyCode())
        assertEquals(AppText.settings_fx_manual_rates_required, lastSnackbarResource())

        addOverride(eur, usd, "1.1")
        otherScreen.onEvent(SettingsEvent.SetDefaultCurrency(usd))
        advanceUntilIdle()
        assertEquals("USD", defaultCurrencyCode())
        assertEquals(0, requests)
        assertEquals(false, db.settingsDao().selectSettingsOnce().loadFxRates)

        send(SettingsEvent.SetLoadFxRates(true))
        advanceUntilIdle()
        otherScreen.getLatestFxRates(api)
        otherScreen.getLatestFxRates(api)
        assertEquals(1, requests)
        assertDecimalsEqual(BigDecimal("1.1"), override(eur, usd).rate)
    }

    @Test
    fun `turning off downloads discards an in-flight daily response`() = dbTest {
        createViewModel()
        val api = DelayedRates(mapOf("USD" to BigDecimal("1.25")))
        val refresh = launch { viewModel.getLatestFxRates(api) }
        api.started.await()
        send(SettingsEvent.SetLoadFxRates(false))
        advanceUntilIdle()
        api.resume.complete(Unit)
        refresh.join()

        assertTrue(db.fxRateDao().getFxRatesForDate(LocalDate.now().minusDays(1)).isEmpty())
    }

    // region Default currency

    @Test
    fun `concurrent refreshes count a foreign expense only once and a stale response is ignored`() = dbTest {
        insertAccount(id = 1, currency = usd)
        insertCategory(id = 10)
        insertCategory(id = 11, parentCategoryId = 10)
        val today = LocalDate.now()
        insertTransaction(
            Transaction(
                id = 1,
                accountId = 1,
                categoryId = 11,
                creationDate = today,
                sourceCurrency = usd,
                sourceAmount = BigDecimal("100"),
            ),
        )
        createViewModel()
        val slowApi = DelayedRates(mapOf("USD" to BigDecimal("2")))
        val refresh = launch { viewModel.getLatestFxRates(slowApi) }
        slowApi.started.await()
        viewModel.getLatestFxRates(apiReturning("USD" to BigDecimal("1.25"), "EUR" to BigDecimal.ONE))
        slowApi.resume.complete(Unit)
        refresh.join()

        assertEquals(2, db.fxRateDao().getFxRatesForDate(today.minusDays(1)).size)
        val summary = db.categoryDao().selectParentCategoriesWithSummary(today, today, false).first()
        assertEquals(10, summary.keys.single().id)
        assertDecimalsEqual(BigDecimal("80"), summary.values.single())
    }

    @Test
    fun `empty response leaves existing rates and currency unchanged`() = dbTest {
        val date = LocalDate.now().minusDays(1)
        db.fxRateDao().insert(FxRate(date = date, baseCcy = eur, targetCcy = usd, rate = BigDecimal("1.2")))
        val before = db.fxRateDao().getFxRatesForDate(date)
        createViewModel(apiReturning())

        send(SettingsEvent.SetDefaultCurrency(usd))
        advanceUntilIdle()

        assertEquals("EUR", defaultCurrencyCode())
        assertEquals(before, db.fxRateDao().getFxRatesForDate(date))
        assertEquals(AppText.settings_fx_rates_failed, lastSnackbarResource())
    }

    @Test
    fun `invalid quotes and identity pairs cannot replace rates`() = dbTest {
        val date = LocalDate.now().minusDays(1)
        insertAccount(id = 1, currency = eur)
        db.fxRateDao().insert(FxRate(date = date, baseCcy = eur, targetCcy = gbp, rate = BigDecimal("0.8")))
        val before = db.fxRateDao().getFxRatesForDate(date)
        createViewModel(
            apiReturning(
                "USD" to BigDecimal.ONE,
                "EUR" to BigDecimal.ZERO,
                "GBP" to BigDecimal("-1"),
                "INVALID" to BigDecimal.ONE,
                "RSD" to BigDecimal("200000000"),
            ),
        )

        send(SettingsEvent.SetDefaultCurrency(usd))
        advanceUntilIdle()

        assertEquals("EUR", defaultCurrencyCode())
        assertEquals(before, db.fxRateDao().getFxRatesForDate(date))
        assertEquals(AppText.settings_fx_rates_failed, lastSnackbarResource())
    }

    @Test
    fun `failed inverse insert rolls back both the direct quote and the deletion`() = dbTest {
        val date = LocalDate.now().minusDays(1)
        db.fxRateDao().insert(FxRate(date = date, baseCcy = eur, targetCcy = gbp, rate = BigDecimal("0.8")))
        val before = db.fxRateDao().getFxRatesForDate(date)
        db.openHelper.writableDatabase.execSQL(
            """
            CREATE TRIGGER reject_inverse BEFORE INSERT ON FX_RATE
            WHEN NEW.BASE_CCY='EUR' AND NEW.TARGET_CCY='USD'
            BEGIN SELECT RAISE(ABORT, 'inverse rejected'); END
            """.trimIndent(),
        )
        createViewModel(apiReturning("EUR" to BigDecimal("0.9")))

        send(SettingsEvent.SetDefaultCurrency(usd))
        advanceUntilIdle()

        assertEquals(before, db.fxRateDao().getFxRatesForDate(date))
        assertEquals("EUR", defaultCurrencyCode())
    }

    @Test
    fun `late refresh cannot overwrite the rates of the newly selected currency`() = dbTest {
        val slowApi = DelayedRates(mapOf("GBP" to BigDecimal("0.8")))
        createViewModel(apiReturning("EUR" to BigDecimal("0.9")))
        val refresh = launch { viewModel.getLatestFxRates(slowApi) }
        slowApi.started.await()
        send(SettingsEvent.SetDefaultCurrency(usd))
        advanceUntilIdle()
        slowApi.resume.complete(Unit)
        refresh.join()

        assertEquals("USD", defaultCurrencyCode())
        val rates = db.fxRateDao().getFxRatesForDate(LocalDate.now().minusDays(1))
        assertEquals(2, rates.size)
        assertDecimalsEqual(BigDecimal("0.9"), rates.single { it.baseCcy == usd && it.targetCcy == eur }.rate)
    }

    @Test
    fun `default currency is changed when its rates are loaded`() = dbTest {
        createViewModel(
            object : FxRatesApi {
                override suspend fun getRates(date: LocalDate, baseCcySymbol: String) =
                    mapOf("EUR" to BigDecimal("0.9"))
            },
        )

        send(SettingsEvent.SetDefaultCurrency(usd))
        advanceUntilIdle()

        assertEquals("USD", defaultCurrencyCode())
        assertEquals(AppText.settings_fx_rates_updated, lastSnackbarResource())
        val rate = db.fxRateDao().getFxRatesForDate(LocalDate.now().minusDays(1))
            .single { it.baseCcy == usd }
        assertDecimalsEqual(BigDecimal("0.9"), rate.rate)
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
    fun `saving an unchanged rounded inverse keeps both original rows`() = dbTest {
        createViewModel()
        addOverride(usd, eur, "150000000")
        val before = db.fxRateOverrideDao().selectAllOnce()

        send(
            SettingsEvent.EditFxRateOverride(override(eur, usd), rateOnly = true),
            SettingsEvent.SaveFxRateOverride,
        )
        advanceUntilIdle()

        assertEquals(before, db.fxRateOverrideDao().selectAllOnce())
        assertDecimalsEqual(BigDecimal("150000000"), override(usd, eur).rate)
        assertNull(viewModel.state.value.fxRateOverrideDraft)
    }

    @Test
    fun `different scale alone is not a change but a different currency is`() = dbTest {
        createViewModel()
        db.fxRateOverrideDao().insert(
            listOf(
                FxRateOverride(baseCcy = usd, targetCcy = eur, rate = BigDecimal("2.0")),
                FxRateOverride(baseCcy = eur, targetCcy = usd, rate = BigDecimal("0.5")),
            ),
        )
        val original = override(usd, eur)
        send(
            SettingsEvent.EditFxRateOverride(original),
            SettingsEvent.SetFxRateOverrideRate("2.000"),
            SettingsEvent.SaveFxRateOverride,
        )
        advanceUntilIdle()
        assertEquals(original.id, override(usd, eur).id)

        send(
            SettingsEvent.EditFxRateOverride(original),
            SettingsEvent.SetFxRateOverrideTarget(gbp),
            SettingsEvent.SaveFxRateOverride,
        )
        advanceUntilIdle()
        assertDecimalMapsEqual(
            mapOf(("USD" to "GBP") to BigDecimal("2"), ("GBP" to "USD") to BigDecimal("0.5")),
            overrides(),
        )
    }

    @Test
    fun `adding a manual rate stores it with the inverse rate`() = dbTest {
        createViewModel()

        addOverride(usd, eur, "0,8")

        assertDecimalMapsEqual(
            mapOf(("USD" to "EUR") to BigDecimal("0.8"), ("EUR" to "USD") to BigDecimal("1.25")),
            overrides(),
        )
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

        assertDecimalMapsEqual(
            mapOf(("USD" to "EUR") to BigDecimal("3"), ("EUR" to "USD") to BigDecimal("0.33333333")),
            overrides(),
        )
    }

    @Test
    fun `manual rate of an existing pair is not added again`() = dbTest {
        createViewModel()
        addOverride(usd, eur, "0.8")

        addOverride(usd, eur, "0.7")
        assertEquals(AppText.settings_fx_override_duplicate, lastSnackbarResource())
        addOverride(eur, usd, "1.3")
        assertEquals(AppText.settings_fx_override_duplicate, lastSnackbarResource())

        assertDecimalMapsEqual(
            mapOf(("USD" to "EUR") to BigDecimal("0.8"), ("EUR" to "USD") to BigDecimal("1.25")),
            overrides(),
        )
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

        assertDecimalMapsEqual(
            mapOf(("EUR" to "USD") to BigDecimal("2"), ("USD" to "EUR") to BigDecimal("0.5")),
            overrides(),
        )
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

        assertDecimalMapsEqual(
            mapOf(("USD" to "EUR") to BigDecimal("0.5"), ("EUR" to "USD") to BigDecimal("2")),
            overrides(),
        )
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

        assertDecimalMapsEqual(
            mapOf(("USD" to "RSD") to BigDecimal("100"), ("RSD" to "USD") to BigDecimal("0.01")),
            overrides(),
        )
    }

    @Test
    fun `removing a manual rate removes the inverse rate too`() = dbTest {
        createViewModel()
        addOverride(usd, eur, "0.8")
        addOverride(usd, rsd, "100")

        send(SettingsEvent.DeleteFxRateOverride(override(eur, usd)))
        advanceUntilIdle()

        assertDecimalMapsEqual(
            mapOf(("USD" to "RSD") to BigDecimal("100"), ("RSD" to "USD") to BigDecimal("0.01")),
            overrides(),
        )
    }

    // endregion

    // region Rates used in calculations

    @Test
    fun `latest rates use manual rates instead of downloaded ones`() = dbTest {
        db.fxRateDao().insert(
            listOf(
                FxRate(baseCcy = usd, targetCcy = eur, rate = BigDecimal("0.95")),
                FxRate(baseCcy = gbp, targetCcy = eur, rate = BigDecimal("1.2")),
            ),
        )
        createViewModel()
        addOverride(usd, eur, "0.8")

        val rates = db.fxRateDao().getLatestFxRates().first()
            .associate { (it.baseCcy.currencyCode to it.targetCcy.currencyCode) to it.rate }

        assertDecimalMapsEqual(
            mapOf(
                ("USD" to "EUR") to BigDecimal("0.8"),
                ("EUR" to "USD") to BigDecimal("1.25"),
                ("GBP" to "EUR") to BigDecimal("1.2"),
            ),
            rates,
        )
    }

    @Test
    fun `statistics use manual rates instead of downloaded ones`() = dbTest {
        insertAccount(id = 1, currency = usd)
        insertCategory(id = 10)
        insertTransaction(
            Transaction(id = 1, accountId = 1, categoryId = 10, sourceAmount = BigDecimal("100"), sourceCurrency = usd),
        )
        db.fxRateDao().insert(FxRate(baseCcy = usd, targetCcy = eur, rate = BigDecimal("0.95")))
        createViewModel()
        addOverride(usd, eur, "0.5")

        val today = LocalDate.now()
        val summary = db.categoryDao().selectParentCategoriesWithSummary(today, today, includeArchived = false).first()

        assertDecimalsEqual(BigDecimal("50"), summary.values.single())
    }

    // endregion

    @Test
    fun `manual rates never accept scientific notation`() = dbTest {
        createViewModel()
        for (text in listOf("1e2", "1E2147483647", "1e-2147483647")) {
            addOverride(usd, eur, text)
            assertEquals(AppText.settings_fx_override_invalid_rate, lastSnackbarResource())
            assertTrue(overrides().isEmpty())
        }
    }

    @Test
    fun `extreme external rates are skipped before reciprocal calculation`() = dbTest {
        createViewModel(
            apiReturning(
                "EUR" to BigDecimal("1E-2147483647"),
                "GBP" to BigDecimal("1E2147483647"),
                "RSD" to BigDecimal("100"),
            ),
        )
        send(SettingsEvent.SetDefaultCurrency(usd))
        advanceUntilIdle()
        val rates = db.fxRateDao().getFxRatesForDate(LocalDate.now().minusDays(1))
        assertEquals(2, rates.size)
        assertDecimalsEqual(BigDecimal("100"), rates.single { it.baseCcy == usd && it.targetCcy == rsd }.rate)
    }

    @Test
    fun `manual inverse at an exact half rounds to eight places with half even`() = dbTest {
        createViewModel()
        addOverride(usd, eur, "512.000")
        assertDecimalsEqual(BigDecimal("512"), override(usd, eur).rate)
        assertDecimalsEqual(BigDecimal("0.00195312"), override(eur, usd).rate)
    }

    @Test
    fun `scaled zero and a rate whose inverse rounds to zero are rejected`() = dbTest {
        createViewModel()
        addOverride(usd, eur, "0.00000000")
        assertEquals(AppText.settings_fx_override_invalid_rate, lastSnackbarResource())
        assertTrue(overrides().isEmpty())
        addOverride(usd, eur, "200000000")
        assertEquals(AppText.settings_fx_override_invalid_rate, lastSnackbarResource())
        assertTrue(overrides().isEmpty())
    }
}
