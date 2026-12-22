package ru.glockapps.whereismymoney.model.notifications

import ru.glockapps.whereismymoney.model.enums.transaction.DecimalSeparator

/** Quote all user text except the two placeholders and literal .* wildcards. */
internal class NotificationPattern(pattern: String, separator: DecimalSeparator = DecimalSeparator.AUTO) {
    data class Match(val amount: String, val merchant: String?)

    private val hasMerchant = MERCHANT in pattern
    private val number = number(separator)
    private val expression = if (isValid(pattern)) compile(withTail(pattern.normalizedNotificationText())) else null

    /** Fixed text that starts every matching message. Too short a text could also occur inside a message. */
    val head: String? = pattern.normalizedNotificationText().substringBefore(AMOUNT).split(gap, 2).first().trim()
        .takeIf { text -> text.count { it.isLetterOrDigit() } >= 4 }

    // A merchant before the amount must not swallow an earlier amount and leave the balance as the payment.
    private val earlierAmount = pattern.normalizedNotificationText().takeIf { MERCHANT in it.substringBefore(AMOUNT) }
        ?.substringAfter(AMOUNT, "")?.trim()?.substringBefore(' ')?.takeWhile { it.isLetter() || it.category == '€'.category }
        ?.takeIf { it.isNotEmpty() }?.let { Regex("[0-9] ?" + Regex.escape(it) + "(?!\\p{L})") }

    fun match(text: String): Match? {
        val result = expression?.matchEntire(text.normalizedNotificationText()) ?: return null
        val merchant = if (hasMerchant) result.groups["merchant"]?.value?.trim() else null
        // Do not turn two concatenated payments into a single draft.
        if (merchant != null && anotherAmount.containsMatchIn(merchant)) return null
        if (merchant != null && earlierAmount?.containsMatchIn(merchant) == true) return null
        return Match(result.groups["amount"]!!.value, merchant)
    }

    private fun compile(pattern: String): Regex {
        val body = pattern.removeSuffix(".")
        val gaps = gap.findAll(body).toList()
        return Regex(
            buildString {
                append(literal(body.substring(0, gaps.firstOrNull()?.range?.first ?: body.length)))
                for ((index, token) in gaps.withIndex()) {
                    // Lock intermediate matches to avoid exponential retries with many wildcards.
                    val intermediate = index < gaps.lastIndex
                    if (intermediate) append("(?>")
                    append(if (token.value == MERCHANT) "(?<merchant>.{0,$MAX_MERCHANT}?)" else ".*?")
                    val start = token.range.last + 1
                    val next = gaps.getOrNull(index + 1)?.range?.first ?: body.length
                    append(literal(body.substring(start, next)))
                    if (intermediate) append(')')
                }
                if (pattern.endsWith('.')) append("\\.?")
            },
        )
    }

    private fun literal(part: String): String {
        if (AMOUNT !in part) return Regex.escape(part)
        val before = part.substringBefore(AMOUNT)
        val after = part.substringAfter(AMOUNT)
        val prefix = before.removeSuffix(" ")
        return buildString {
            append(Regex.escape(prefix))
            if (before.endsWith(' ')) append(" ?")
            // The amount must be a whole number, not the tail of a card number, date or time.
            when {
                before.isEmpty() -> append("(?<![0-9.,+*/-])(?<![0-9]['’])")
                prefix.isEmpty() -> append("(?<![0-9.,*/])(?<![0-9]['’-])")
                before.endsWith(' ') -> append("(?<![0-9])")
            }
            append(NOT_DATE_OR_TIME)
            append("(?<amount>$number)(?![0-9]|[.,:/'’-][0-9])")
            if (after.startsWith(' ')) append(" ?")
            append(Regex.escape(after.removePrefix(" ")))
        }
    }

    companion object {
        private const val AMOUNT = "\$AMOUNT"
        private const val MERCHANT = "\$MERCHANT"

        // A longer match means that the placeholder has swallowed other parts of the message.
        private const val MAX_MERCHANT = 30
        private val gap = Regex(Regex.escape(".*") + "|" + Regex.escape(MERCHANT))

        private val anotherAmount = Regex("""\p{Sc} ?[0-9]++(?:[ .,'’][0-9]{3})*+[.,][0-9]{2}(?![0-9])""")
        private const val NOT_DATE_OR_TIME =
            """(?<!(?<![0-9])[0-9]{1,2}:)(?!(?:0?[1-9]|[12][0-9]|3[01])\.(?:0[1-9]|1[0-2]) [0-9]{1,2}:[0-9]{2})"""

        /**
         * Any text may follow the pattern. Otherwise a forgotten .* at the end makes the balance look like the payment.
         * A placeholder at the end is bounded only by the end of the message, so such a pattern has to match the whole text.
         */
        private fun withTail(pattern: String): String {
            val body = pattern.removeSuffix(".")
            return if (pattern.endsWith(".*") || body.endsWith(AMOUNT) || body.endsWith(MERCHANT)) pattern else "$body.*"
        }

        /** Thousands can be separated by commas (also 1,23,456 as in India), dots, apostrophes or spaces, but not by the decimal separator. */
        private fun number(separator: DecimalSeparator): String = buildList {
            val thousands = "[1-9][0-9]{0,2}"
            if (separator != DecimalSeparator.COMMA) {
                add("""(?:$thousands(?:,[0-9]{3})++|[1-9][0-9]?(?:,[0-9]{2}(?=,))++,[0-9]{3})(?:\.[0-9]{1,2})?""")
            }
            if (separator != DecimalSeparator.DOT) add("""$thousands(?:\.[0-9]{3})++(?:,[0-9]{1,2})?""")
            val decimal = when (separator) {
                DecimalSeparator.AUTO -> "[.,]"
                DecimalSeparator.DOT -> "\\."
                DecimalSeparator.COMMA -> ","
            }
            add("""(?:$thousands(?:['’][0-9]{3})++|$thousands(?: [0-9]{3})++|[0-9]++)(?:$decimal[0-9]{1,2})?""")
        }.joinToString("|", "(?>", ")")

        fun isValid(pattern: String): Boolean = AMOUNT in pattern && pattern.indexOf(AMOUNT) == pattern.lastIndexOf(AMOUNT) &&
            pattern.indexOf(MERCHANT) == pattern.lastIndexOf(MERCHANT)
    }
}
