package ru.glockapps.whereismymoney.model.notifications

import ru.glockapps.whereismymoney.common.ext.isPositive
import ru.glockapps.whereismymoney.common.ext.toPlainDecimalOrNull
import ru.glockapps.whereismymoney.model.database.entities.ActiveBankChannel
import ru.glockapps.whereismymoney.model.enums.transaction.DecimalSeparator
import ru.glockapps.whereismymoney.model.enums.transaction.TransactionType
import java.math.BigDecimal
import java.util.Currency

internal class BankNotificationParser(val source: ActiveBankChannel) {
    private val pattern = NotificationPattern(source.channel.pattern, source.channel.decimalSeparator)
    val head: String? get() = pattern.head

    fun parse(text: String): ParsedBankTransaction? {
        val channel = source.channel
        if (channel.type !in types) return null
        val match = pattern.match(text) ?: return null
        val amount = match.amount.toNumberOrNull()?.takeIf { it.isPositive() } ?: return null
        return ParsedBankTransaction(channel.type, amount, source.currency, match.merchant.orEmpty())
    }

    /** One or two digits after the last separator are decimals, three digits are thousands. The pattern has checked the format. */
    private fun String.toNumberOrNull(): BigDecimal? {
        val last = takeLastWhile { it.isDigit() }
        val rest = dropLast(last.length)
        val decimals = last.length < 3 && rest.isNotEmpty()
        // 1.234 is a thousand in most currencies, but one dinar and 234 fils in Kuwait.
        val ambiguous = source.channel.decimalSeparator == DecimalSeparator.AUTO && source.currency.defaultFractionDigits > 2
        if (ambiguous && !decimals && (rest.endsWith('.') || rest.endsWith(','))) return null
        val whole = rest.filter { it.isDigit() }
        return (if (decimals) "$whole.$last" else whole + last).toPlainDecimalOrNull()
    }

    companion object {
        val types = listOf(TransactionType.EXPENSE, TransactionType.INCOME, TransactionType.REFUND, TransactionType.TRANSFER)

        fun validPattern(pattern: String): Boolean = NotificationPattern.isValid(pattern)
    }
}

/** The amount is positive for all supported types. The type determines the balance change. */
internal data class ParsedBankTransaction(val type: TransactionType, val amount: BigDecimal, val currency: Currency, val merchant: String)
