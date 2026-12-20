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

internal fun BigDecimal.toLocalizedPlainString(): String = toPlainString().replace(".", DECIMAL_SEPARATOR)

/** Keep the existing keypad format: omit the trailing .0 for amounts with eight or more integer digits. */
fun BigDecimal.toAmountString(): String {
    val amount = round(MAX_DECIMAL_LENGTH).stripTrailingZeros()
    val compact = amount.precision() - amount.scale() >= 8
    val display = if (compact || amount.scale() > 0) amount else amount.setScale(1)
    return display.toLocalizedPlainString()
}

fun BigDecimal.toFxRateString(): String = round(FX_RATE_MAX_DECIMALS).toTransferRateString()

/** Keep the full quote, including downloaded rates smaller than the manual input precision. */
fun BigDecimal.toTransferRateString(): String = stripTrailingZeros().toLocalizedPlainString()

fun impliedRate(source: BigDecimal, target: BigDecimal?): BigDecimal? {
    if (!source.isPositive() || target == null || !target.isPositive()) return null
    return target.divide(source, source.rateScale(), RoundingMode.HALF_EVEN)
}

// Keep enough digits to recover cents even when the source amount is very large.
private fun BigDecimal.rateScale() = maxOf(FX_RATE_MAX_DECIMALS, precision() - scale() + MAX_DECIMAL_LENGTH)

/** Preserve terminating quotients exactly. Round only repeating decimals. */
internal fun BigDecimal.divideTransferRate(divisor: BigDecimal, sourceAmount: BigDecimal): BigDecimal =
    try {
        divide(divisor)
    } catch (_: ArithmeticException) {
        // Allow for leading fractional zeros even when the source amount hasn't been entered yet.
        val magnitude = (precision() - scale()) - (divisor.precision() - divisor.scale())
        val places = maxOf(sourceAmount.rateScale(), scale(), divisor.scale(), FX_RATE_MAX_DECIMALS - magnitude)
        divide(divisor, places, RoundingMode.HALF_EVEN)
    }
