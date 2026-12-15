package ru.glockapps.whereismymoney.common.models.currency

import android.icu.text.DecimalFormatSymbols
import ru.glockapps.whereismymoney.common.ext.round
import ru.glockapps.whereismymoney.common.models.impl.CurrencyDropdownListItem
import ru.glockapps.whereismymoney.common.models.impl.GenericDropdownListItem
import java.math.BigDecimal
import java.util.Currency
import java.util.Locale

object PriceFormatter {
    const val DEFAULT_CURRENCY_CODE = "EUR"
    const val MAX_DECIMAL_LENGTH: Int = 2
    const val FX_RATE_MAX_DECIMALS: Int = 8

    val DEFAULT_CURRENCY: Currency = Currency.getInstance(DEFAULT_CURRENCY_CODE)
    val DECIMAL_SEPARATOR: String
        get() = DecimalFormatSymbols.getInstance(Locale.getDefault()).decimalSeparator.toString()
    val THOUSAND_SEPARATOR: String
        get() = DecimalFormatSymbols.getInstance(Locale.getDefault()).groupingSeparator.toString()

    fun dropdownCountryList() = DEFAULT_CURRENCY_CODE_LIST
        .map { Currency.getInstance(it) }
        .sortedBy { it.displayName }
        .map { CurrencyDropdownListItem(it) }

    fun currencyCodeDropdownList() = DEFAULT_CURRENCY_CODE_LIST
        .map { GenericDropdownListItem(it, Currency.getInstance(it)) }

    fun getCurrencyDropdownListItem(currencyCode: String): CurrencyDropdownListItem =
        dropdownCountryList().first { (it.value as Currency).currencyCode == currencyCode }

    fun formatPrice(price: BigDecimal, symbol: String, locale: Locale = Locale.getDefault()): String {
        val priceFormatted = String.format(locale = locale, "%,.2f", price.round(MAX_DECIMAL_LENGTH))
        return addSymbol(priceFormatted, symbol, locale)
    }

    fun addSymbol(price: String, symbol: String, locale: Locale = Locale.getDefault()): String =
        if (locale == Locale.US ||
            locale == Locale.CANADA ||
            COUNTRIES_WITH_SYMBOL_BEFORE_PRICE.any { it == locale.country }
        ) {
            // Keep minus sign before the symbol: -€200.00 instead of €-200.00
            if (price.startsWith("-")) "-$symbol${price.removePrefix("-")}" else "$symbol$price"
        } else {
            "$price $symbol"
        }

    fun addThousandSeparators(inputPrice: String): String {
        val sign = if (inputPrice.startsWith("-")) "-" else ""
        val price = inputPrice.removePrefix("-").replace(".", DECIMAL_SEPARATOR)
        var formattedPrice = price
            .substringBeforeLast(DECIMAL_SEPARATOR)
            .reversed()
            .chunked(3)
            .joinToString(THOUSAND_SEPARATOR)
            .reversed()

        if (price.contains(DECIMAL_SEPARATOR)) {
            formattedPrice += DECIMAL_SEPARATOR

            val decimalPart = price.substringAfterLast(DECIMAL_SEPARATOR, "")
            if (decimalPart.isNotEmpty()) {
                formattedPrice += decimalPart
            }
        }

        return sign + formattedPrice
    }

    private val DEFAULT_CURRENCY_CODE_LIST =
        listOf(
            "AED",
            "ALL",
            "AMD",
            "ARS",
            "AUD",
            "AZN",
            "BAM",
            "BGN",
            "BOB",
            "BRL",
            "BYN",
            "CAD",
            "CHF",
            "CNY",
            "COP",
            "CZK",
            "DKK",
            "EUR",
            "GBP",
            "GEL",
            "HRK",
            "ILS",
            "INR",
            "ISK",
            "KZT",
            "LKR",
            "MXN",
            "NOK",
            "PKR",
            "PLN",
            "RON",
            "RSD",
            "RUB",
            "SAR",
            "SEK",
            "SIT",
            "SKK",
            "THB",
            "TMT",
            "TRY",
            "TWD",
            "UAH",
            "USD",
            "UZS",
            "VND",
            "ZAR",
        )

    private val COUNTRIES_WITH_SYMBOL_BEFORE_PRICE = listOf(
        "AR",
        "BO",
        "BR",
        "CL",
        "CO",
        "EC",
        "GY",
        "PY",
        "PE",
        "SR",
        "UY",
        "VE",
        "US",
    )
}
