package ru.glockapps.whereismymoney.main

import kotlinx.coroutines.test.advanceUntilIdle
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import ru.glockapps.whereismymoney.common.models.currency.PriceFormatter
import ru.glockapps.whereismymoney.testing.DatabaseTest
import java.util.Currency

class WhereIsMyMoneyViewModelTest : DatabaseTest() {

    @After
    fun resetMainCurrency() = PriceFormatter.setMainCurrency(PriceFormatter.DEFAULT_CURRENCY_CODE)

    @Test
    fun `decimals of amounts follow the main currency from settings`() = dbTest {
        keepCollecting(WhereIsMyMoneyViewModel(db).mainScreen)
        assertEquals(2, PriceFormatter.MAX_DECIMAL_LENGTH)

        for ((code, decimals) in listOf("KWD" to 3, "USD" to 2, "TND" to 3, "EUR" to 2)) {
            db.settingsDao().updateDefaultCurrency(Currency.getInstance(code))
            advanceUntilIdle()
            assertEquals(code, decimals, PriceFormatter.MAX_DECIMAL_LENGTH)
        }
    }
}
