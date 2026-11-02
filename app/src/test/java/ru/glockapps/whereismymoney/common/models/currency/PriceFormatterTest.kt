package ru.glockapps.whereismymoney.common.models.currency

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Currency
import java.util.Locale

class PriceFormatterTest {

    @Test
    fun `US format has symbol before the price and grouping`() {
        assertEquals("$1,234.50", PriceFormatter.formatPrice(1234.5, "$", Locale.US))
    }

    @Test
    fun `minus sign stays before the symbol`() {
        assertEquals("-€200.00", PriceFormatter.formatPrice(-200.0, "€", Locale.US))
    }

    @Test
    fun `European format has symbol after the price`() {
        assertEquals("1.234,50 €", PriceFormatter.formatPrice(1234.5, "€", Locale.GERMANY))
    }

    @Test
    fun `countries from the list get the symbol before the price`() {
        assertEquals("R$10", PriceFormatter.addSymbol("10", "R$", Locale.forLanguageTag("pt-BR")))
        assertEquals("10 €", PriceFormatter.addSymbol("10", "€", Locale.FRANCE))
    }

    @Test
    fun `prices are rounded to two decimals`() {
        assertEquals("$0.13", PriceFormatter.formatPrice(0.129, "$", Locale.US))
    }

    @Test
    fun `currency list contains default currency and finds items by code`() {
        assertEquals("EUR", PriceFormatter.DEFAULT_CURRENCY.currencyCode)
        val usd = PriceFormatter.getCurrencyDropdownListItem("USD")
        assertEquals(Currency.getInstance("USD"), usd.value)
        assertTrue(PriceFormatter.dropdownCountryList().any { it.value == PriceFormatter.DEFAULT_CURRENCY })
    }
}
