package ru.glockapps.whereismymoney.common.ext

import ru.glockapps.whereismymoney.common.models.currency.PriceFormatter.DECIMAL_SEPARATOR
import ru.glockapps.whereismymoney.common.models.currency.PriceFormatter.FX_RATE_MAX_DECIMALS
import ru.glockapps.whereismymoney.common.models.currency.PriceFormatter.MAX_DECIMAL_LENGTH
import java.math.BigDecimal
import java.math.RoundingMode

/** Numeric equality ignores scale. Kotlin == delegates to [BigDecimal.equals], which includes it. */
fun BigDecimal.isEqualTo(other: BigDecimal): Boolean = compareTo(other) == 0
fun BigDecimal.isZero(): Boolean = signum() == 0
fun BigDecimal.isPositive(): Boolean = signum() > 0
fun BigDecimal.isNegative(): Boolean = signum() < 0

fun BigDecimal.round(decimals: Int): BigDecimal = setScale(decimals, RoundingMode.HALF_EVEN)

fun BigDecimal.divideAmount(divisor: BigDecimal): BigDecimal =
    divide(divisor, MAX_DECIMAL_LENGTH, RoundingMode.HALF_EVEN)

fun BigDecimal.inverseRate(): BigDecimal = BigDecimal.ONE.divide(this, FX_RATE_MAX_DECIMALS, RoundingMode.HALF_EVEN)

/** Keep the existing keypad format: omit the trailing .0 for amounts with eight or more integer digits. */
fun BigDecimal.toAmountString(): String {
    val amount = round(MAX_DECIMAL_LENGTH).stripTrailingZeros()
    val compact = amount.precision() - amount.scale() >= 8
    val display = if (compact || amount.scale() > 0) amount else amount.setScale(1)
    return display.toPlainString().replace(".", DECIMAL_SEPARATOR)
}

fun BigDecimal.toFxRateString(): String =
    round(FX_RATE_MAX_DECIMALS).stripTrailingZeros().toPlainString().replace(".", DECIMAL_SEPARATOR)
