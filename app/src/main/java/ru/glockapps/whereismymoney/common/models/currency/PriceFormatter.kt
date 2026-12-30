package ru.glockapps.whereismymoney.common.models.currency

import android.icu.text.DecimalFormatSymbols
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import ru.glockapps.whereismymoney.common.ext.round
import ru.glockapps.whereismymoney.common.models.impl.CurrencyDropdownListItem
import ru.glockapps.whereismymoney.common.models.impl.GenericDropdownListItem
import java.math.BigDecimal
import java.util.Currency
import java.util.Locale

object PriceFormatter {
    const val DEFAULT_CURRENCY_CODE = "EUR"
    private const val DEFAULT_DECIMAL_LENGTH = 2
    private const val LONG_DECIMAL_LENGTH = 3

    /** Balances keep every digit that any currency may use, so changing the main currency never truncates them. */
    const val BALANCE_DECIMAL_LENGTH: Int = LONG_DECIMAL_LENGTH
    const val FX_RATE_MAX_DECIMALS: Int = 8

    /** Decimals of amounts, set by the main currency of the app. Compose state, so visible prices follow the change. */
    var MAX_DECIMAL_LENGTH: Int by mutableIntStateOf(DEFAULT_DECIMAL_LENGTH)
        private set

    val DEFAULT_CURRENCY: Currency = Currency.getInstance(DEFAULT_CURRENCY_CODE)
    val DECIMAL_SEPARATOR: String
        get() = DecimalFormatSymbols.getInstance(Locale.getDefault()).decimalSeparator.toString()
    val THOUSAND_SEPARATOR: String
        get() = DecimalFormatSymbols.getInstance(Locale.getDefault()).groupingSeparator.toString()

    fun setMainCurrency(currencyCode: String) {
        MAX_DECIMAL_LENGTH =
            if (currencyCode in THREE_DECIMAL_CURRENCY_CODES) LONG_DECIMAL_LENGTH else DEFAULT_DECIMAL_LENGTH
    }

    fun dropdownCountryList() = DEFAULT_CURRENCY_CODE_LIST
        .map { Currency.getInstance(it) }
        .sortedBy { it.displayName }
        .map { CurrencyDropdownListItem(it) }

    fun currencyCodeDropdownList() = DEFAULT_CURRENCY_CODE_LIST
        .map { GenericDropdownListItem(it, Currency.getInstance(it)) }

    fun getCurrencyDropdownListItem(currencyCode: String): CurrencyDropdownListItem =
        dropdownCountryList().first { (it.value as Currency).currencyCode == currencyCode }

    fun formatPrice(price: BigDecimal, symbol: String, locale: Locale = Locale.getDefault()): String {
        val priceFormatted = String.format(locale = locale, "%,.${MAX_DECIMAL_LENGTH}f", price.round(MAX_DECIMAL_LENGTH))
        return addSymbol(priceFormatted, symbol, locale)
    }

    fun addSymbol(price: String, symbol: String, locale: Locale = Locale.getDefault()): String = if (locale == Locale.US ||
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

    private val THREE_DECIMAL_CURRENCY_CODES = setOf("BHD", "IQD", "JOD", "KWD", "LYD", "OMR", "TND")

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
            "CLP",
            "CNY",
            "COP",
            "CZK",
            "DKK",
            "DOP",
            "EGP",
            "EUR",
            "GBP",
            "GEL",
            "HKD",
            "HRK",
            "HUF",
            "IDR",
            "ILS",
            "INR",
            "ISK",
            "JPY",
            "KES",
            "KGS",
            "KRW",
            "KWD",
            "KZT",
            "LKR",
            "MAD",
            "MDL",
            "MKD",
            "MXN",
            "MYR",
            "NGN",
            "NOK",
            "NZD",
            "PEN",
            "PHP",
            "PKR",
            "PLN",
            "PYG",
            "QAR",
            "RON",
            "RSD",
            "RUB",
            "SAR",
            "SEK",
            "SGD",
            "SIT",
            "SKK",
            "THB",
            "TJS",
            "TMT",
            "TND",
            "TRY",
            "TWD",
            "UAH",
            "USD",
            "UYU",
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
