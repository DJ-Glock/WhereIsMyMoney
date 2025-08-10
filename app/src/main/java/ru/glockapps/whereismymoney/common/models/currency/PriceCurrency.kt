package ru.glockapps.cafemanager.common.models.currency

import ru.glockapps.cafemanager.common.models.impl.CurrencyDropdownListItem
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale

object PriceCurrency {
    const val DEFAULT_CURRENCY_CODE = "EUR"
    val DEFAULT_CURRENCY = Currency.getInstance(DEFAULT_CURRENCY_CODE)

    fun dropdownCountryList() = DEFAULT_CURRENCY_CODE_LIST
        .map { Currency.getInstance(it) }
        .sortedBy { it.displayName }
        .map { CurrencyDropdownListItem(it) }

    fun getCurrencyDropdownListItem(currencyCode: String): CurrencyDropdownListItem =
        dropdownCountryList().first { (it.value as Currency).currencyCode == currencyCode }

    fun formatPrice(price: Double, symbol: String, locale: Locale = Locale.getDefault()): String {
        val priceFormatted = NumberFormat.getInstance(locale).format(price)

        return if (locale == Locale.US ||
            locale == Locale.CANADA ||
            COUNTRIES_WITH_SYMBOL_BEFORE_PRICE.any { it == locale.country }
        ) {
            "$symbol$priceFormatted"
        } else {
            "$priceFormatted $symbol"
        }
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
