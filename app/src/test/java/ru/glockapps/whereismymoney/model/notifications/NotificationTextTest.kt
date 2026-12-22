package ru.glockapps.whereismymoney.model.notifications

import org.junit.Assert.assertEquals
import org.junit.Test

class NotificationTextTest {
    private val message = "*9890 Оплата PAY.MTS.RU: 5RUB 22.12 15:59 Доступно 38123.49RUB"
    private val pattern = NotificationPattern("*9890 Оплата \$MERCHANT: \$AMOUNTRUB .*")

    @Test
    fun `line breaks and special spaces become single spaces`() {
        for (space in listOf("\n", "\r\n", "\r", " \n\n ", "\t", "\u000B", "\u0085", "\u00A0", "\u2009", "\u202F", "\u2028", "\u2029")) {
            val text = message.replace(" ", space) + space
            assertEquals(message, text.normalizedNotificationText())
            assertEquals(NotificationPattern.Match("5", "PAY.MTS.RU"), pattern.match(text))
        }
    }

    @Test
    fun `invisible characters are ignored in messages and patterns`() {
        for (mark in listOf("\u200B", "\u200E", "\u2060", "\u2068", "\u2069", "\uFEFF", "\u00AD", "\u0000", "\u001F", "\uFE0F")) {
            val text = message.toList().joinToString(mark, mark, mark)
            assertEquals(message, text.normalizedNotificationText())
            assertEquals(NotificationPattern.Match("5", "PAY.MTS.RU"), pattern.match(text))
            val marked = NotificationPattern("$mark*9890 Оплата$mark \$MERCHANT: \$AMOUNTRUB .*$mark")
            assertEquals(NotificationPattern.Match("5", "PAY.MTS.RU"), marked.match(message))
        }
    }
}
