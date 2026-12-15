package ru.glockapps.whereismymoney.common.models.currency

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.math.BigDecimal
import java.util.Currency
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
class PriceFormatterTest {

    @Test
    fun `thousand separators keep the minus sign in front of the digits`() {
        val defaultLocale = Locale.getDefault()
        Locale.setDefault(Locale.US)
        try {
            assertEquals("-100", PriceFormatter.addThousandSeparators("-100"))
            assertEquals("-1,000", PriceFormatter.addThousandSeparators("-1000"))
            assertEquals("-123,456.5", PriceFormatter.addThousandSeparators("-123456.5"))
            assertEquals("-", PriceFormatter.addThousandSeparators("-"))
            assertEquals("1,000.", PriceFormatter.addThousandSeparators("1000."))
            assertEquals("100", PriceFormatter.addThousandSeparators("100"))
        } finally {
            Locale.setDefault(defaultLocale)
        }
    }

    @Test
    fun `US format has symbol before the price and grouping`() {
        assertEquals("$1,234.50", PriceFormatter.formatPrice(BigDecimal("1234.5"), "$", Locale.US))
    }

    @Test
    fun `minus sign stays before the symbol`() {
        assertEquals("-€200.00", PriceFormatter.formatPrice(-BigDecimal("200"), "€", Locale.US))
    }

    @Test
    fun `European format has symbol after the price`() {
        assertEquals("1.234,50 €", PriceFormatter.formatPrice(BigDecimal("1234.5"), "€", Locale.GERMANY))
    }

    @Test
    fun `countries from the list get the symbol before the price`() {
        assertEquals("R$10", PriceFormatter.addSymbol("10", "R$", Locale.forLanguageTag("pt-BR")))
        assertEquals("10 €", PriceFormatter.addSymbol("10", "€", Locale.FRANCE))
    }

    @Test
    fun `prices are rounded to two decimals`() {
        assertEquals("$0.13", PriceFormatter.formatPrice(BigDecimal("0.129"), "$", Locale.US))
    }

    @Test
    fun `currency list contains default currency and finds items by code`() {
        assertEquals("EUR", PriceFormatter.DEFAULT_CURRENCY.currencyCode)
        val usd = PriceFormatter.getCurrencyDropdownListItem("USD")
        assertEquals(Currency.getInstance("USD"), usd.value)
        assertTrue(PriceFormatter.dropdownCountryList().any { it.value == PriceFormatter.DEFAULT_CURRENCY })
    }

    @Test
    fun `price formatting uses half even for ties and retains cents above binary precision`() {
        assertEquals("$2.68", PriceFormatter.formatPrice(BigDecimal("2.685"), "$", Locale.US))
        assertEquals("-2,68 €", PriceFormatter.formatPrice(BigDecimal("-2.675"), "€", Locale.GERMANY))
        assertEquals(
            "$9,007,199,254,740,993.01",
            PriceFormatter.formatPrice(BigDecimal("9007199254740993.01"), "$", Locale.US),
        )
    }
}
