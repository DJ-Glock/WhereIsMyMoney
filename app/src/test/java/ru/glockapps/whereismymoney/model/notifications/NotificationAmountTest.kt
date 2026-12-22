package ru.glockapps.whereismymoney.model.notifications

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NotificationAmountTest {
    private val message = "*9890 Оплата PAY.MTS.RU: 5RUB 22.12 15:59 Доступно 38123.49RUB"

    private fun amount(pattern: String, text: String = message) = NotificationPattern(pattern).match(text)?.amount

    @Test
    fun `the payment amount is found with or without the currency in the pattern`() {
        for (tail in listOf("\$AMOUNTRUB .*", "\$AMOUNT RUB .*", "\$AMOUNT .*", "\$AMOUNT.*")) {
            for (head in listOf("*9890 Оплата \$MERCHANT: ", "*9890 Оплата .*: ", "*9890 .* ", ".* ", ".*")) {
                for (sum in listOf("5", "5.50", "1 234,56", "1,234.56")) {
                    for (gap in if ("AMOUNTRUB" in tail) listOf("") else listOf("", " ")) {
                        val text = message.replace("5RUB 22", "$sum${gap}RUB 22")
                        assertEquals("$head$tail | $text", sum, amount(head + tail, text))
                    }
                }
            }
        }
        assertEquals("PAY.MTS.RU", NotificationPattern("*9890 Оплата \$MERCHANT: \$AMOUNT .*").match(message)?.merchant)
    }

    @Test
    fun `card numbers dates times and balances are not payment amounts`() {
        val withoutAmount = "*9890 Вход 22.12 15:59 OK"
        for (pattern in listOf(".* \$AMOUNT .*", ".*\$AMOUNT.*", ".*: \$AMOUNT .*", ".*:\$AMOUNT.*")) {
            assertNull(pattern, amount(pattern, withoutAmount))
        }
        assertNull(amount(".* \$AMOUNT.*", "Вход 22.12.2026"))
        assertNull(amount(".* \$AMOUNT.*", "Вход 2026-12-22"))
        assertNull(amount("*9890 \$AMOUNT.*", "*98905RUB"))
        assertNull(amount("*9890 Оплата \$MERCHANT: \$AMOUNT RUB", "*9890 Оплата SHOP 5RUB. Доступно: 100RUB"))
    }

    @Test
    fun `any text may follow a pattern that ends with text`() {
        for (start in listOf("*9890 Оплата .* ", "*9890 Оплата \$MERCHANT: ", "*9890 .* ")) {
            for (end in listOf("\$AMOUNTRUB", "\$AMOUNT RUB", "\$AMOUNT RUB.")) assertEquals(start + end, "5", amount(start + end))
        }
        val sentence = "Your payment of € \$AMOUNT to \$MERCHANT has been successfully processed."
        for (end in listOf("", ".", ". More details", "\nMore details")) {
            val text = "Your payment of €30.48 to LEDO has been successfully processed$end"
            assertEquals(text, NotificationPattern.Match("30.48", "LEDO"), NotificationPattern(sentence).match(text))
        }
    }

    @Test
    fun `a pattern that ends with a placeholder has to match the whole message`() {
        val merchantLast = NotificationPattern("Оплата \$AMOUNT RUB \$MERCHANT").match("Оплата 5RUB PAY.MTS.RU")
        assertEquals(NotificationPattern.Match("5", "PAY.MTS.RU"), merchantLast)
        val sentence = NotificationPattern("Paid \$AMOUNT EUR to \$MERCHANT.")
        for (end in listOf("", ".")) assertEquals(NotificationPattern.Match("5", "LEDO"), sentence.match("Paid 5 EUR to LEDO$end"))
        assertEquals("500", amount("Карта .* \$AMOUNT", "Карта 1234, списание 500"))
        assertNull(amount("Списание \$AMOUNT", "Списание 500 отклонено"))
    }

    @Test
    fun `a line break in the pattern is a space`() {
        assertEquals("5", amount("*9890 Оплата\n\$MERCHANT:\r\n\$AMOUNT RUB"))
        assertEquals(true, NotificationPattern.isValid("Оплата\n\$AMOUNT"))
    }

    @Test
    fun `a sign written before the amount is still accepted after a wildcard`() {
        assertEquals("500", amount(".* \$AMOUNT RUB", "Покупка -500 RUB"))
        assertEquals("500", amount("Покупка -\$AMOUNT RUB", "Покупка -500RUB"))
    }

    @Test
    fun `a merchant is limited to 30 characters`() {
        val pattern = NotificationPattern("*9890 Оплата \$MERCHANT: \$AMOUNT RUB .*")
        val longest = "M".repeat(30)
        assertEquals(longest, pattern.match(message.replace("PAY.MTS.RU", longest))?.merchant)
        assertNull(pattern.match(message.replace("PAY.MTS.RU", longest + "M")))
        val wildcard = NotificationPattern("*9890 Оплата .*: \$AMOUNT RUB .*")
        assertEquals("5", wildcard.match(message.replace("PAY.MTS.RU", longest + "M"))?.amount)
    }
}
