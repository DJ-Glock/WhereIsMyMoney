package ru.glockapps.whereismymoney.common.ext

import android.util.Patterns
import java.util.regex.Pattern
import kotlin.text.toDouble

private const val MIN_PASS_LENGTH = 6
private const val PASS_PATTERN = "^(?=.*[0-9])(?=.*[a-z])(?=.*[A-Z])(?=\\S+$).{4,}$"

fun String.isValidEmail(): Boolean = this.isNotBlank() && Patterns.EMAIL_ADDRESS.matcher(this).matches()

fun String.isValidPassword(): Boolean = this.isNotBlank() &&
    this.length >= MIN_PASS_LENGTH &&
    Pattern.compile(PASS_PATTERN).matcher(this).matches()

fun String.passwordMatches(repeated: String): Boolean = this == repeated

fun String.idFromParameter(): String = this.substring(1, this.length - 1)

/** User input without the characters that are not allowed in text fields */
fun String.withoutForbiddenChars(): String = replace(";", "")

fun String.toMyDouble(): Double =
    (this.replace(",", ".").toDoubleOrNull() ?: 0.0).round(2)

/** Number of digits after the decimal separator, either a dot or a comma */
fun String.fractionLength(): Int {
    val separatorIndex = indexOfAny(charArrayOf('.', ','))
    return if (separatorIndex < 0) 0 else length - separatorIndex - 1
}
