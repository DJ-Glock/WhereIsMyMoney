package ru.glockapps.whereismymoney.common.ext

import ru.glockapps.whereismymoney.common.models.currency.PriceFormatter.DECIMAL_SEPARATOR
import ru.glockapps.whereismymoney.common.models.currency.PriceFormatter.FX_RATE_MAX_DECIMALS
import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.round

fun Double.round(decimals: Int): Double {
    var multiplier = 1.0
    repeat(decimals) { multiplier *= 10 }
    return round(this * multiplier) / multiplier
}

/** Amount as the keypad enters it: locale decimal separator and no exponent, e.g. 1.0E7 -> 10000000 */
fun Double.toAmountString(): String =
    BigDecimal.valueOf(round(2)).toPlainString().replace(".", DECIMAL_SEPARATOR)

fun Double.toFxRateString(): String =
    BigDecimal.valueOf(this)
        .setScale(FX_RATE_MAX_DECIMALS, RoundingMode.HALF_UP)
        .stripTrailingZeros()
        .toPlainString()
        .replace(".", DECIMAL_SEPARATOR)
