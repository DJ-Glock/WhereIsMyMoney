package ru.glockapps.whereismymoney.common.ext

import ru.glockapps.whereismymoney.common.models.currency.PriceFormatter.FX_RATE_MAX_DECIMALS
import java.math.BigDecimal

internal const val MAX_INTEGER_DIGITS = 20
private const val MAX_INPUT_LENGTH = MAX_INTEGER_DIGITS + FX_RATE_MAX_DECIMALS + 2 // sign and separator

/** Check length before parsing. A short exponent can expand to billions of digits. */
internal fun String.isBoundedDecimalInput(): Boolean {
    if (length > MAX_INPUT_LENGTH || contains('e', ignoreCase = true)) return false
    val separator = normalizeDecimalSeparator().indexOf('.')
    val sign = if (startsWith('-') || startsWith('+')) 1 else 0
    return (if (separator < 0) length else separator) - sign <= MAX_INTEGER_DIGITS
}

internal fun String.toPlainDecimalOrNull(): BigDecimal? =
    if (isBoundedDecimalInput()) normalizeDecimalSeparator().toBigDecimalOrNull() else null

/** Use Long for the difference because a negative scale can be close to Int.MIN_VALUE. */
internal fun BigDecimal.fitsIntegerLimit(): Boolean =
    precision().toLong() - scale() <= MAX_INTEGER_DIGITS
