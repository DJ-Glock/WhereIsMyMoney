package ru.glockapps.whereismymoney.common.ext

import ru.glockapps.whereismymoney.common.models.currency.PriceFormatter.MAX_DECIMAL_LENGTH
import java.math.BigDecimal

/** User input without the characters that are not allowed in text fields */
fun String.withoutForbiddenChars(): String = replace(";", "")

fun String.toAmount(): BigDecimal =
    toPlainDecimalOrNull()?.round(MAX_DECIMAL_LENGTH)?.takeIf { it.fitsIntegerLimit() } ?: BigDecimal.ZERO

/** Number of digits after the decimal separator, either a dot or a comma */
fun String.fractionLength(): Int {
    val separatorIndex = indexOfAny(charArrayOf('.', ','))
    return if (separatorIndex < 0) 0 else length - separatorIndex - 1
}
