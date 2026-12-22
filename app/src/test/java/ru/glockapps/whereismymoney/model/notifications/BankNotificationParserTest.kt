package ru.glockapps.whereismymoney.model.notifications

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import ru.glockapps.whereismymoney.model.database.entities.ActiveBankChannel
import ru.glockapps.whereismymoney.model.database.entities.BankChannel
import ru.glockapps.whereismymoney.model.enums.transaction.DecimalSeparator
import ru.glockapps.whereismymoney.model.enums.transaction.TransactionType
import ru.glockapps.whereismymoney.testing.assertDecimalsEqual
import java.math.BigDecimal
import java.util.Currency

class BankNotificationParserTest {
    private fun parser(
        pattern: String,
        type: TransactionType = TransactionType.EXPENSE,
        currency: String = "EUR",
        separator: DecimalSeparator = DecimalSeparator.AUTO,
    ): BankNotificationParser {
        val channel = BankChannel(name = "Card", pattern = pattern, type = type, accountId = 1, decimalSeparator = separator)
        return BankNotificationParser(ActiveBankChannel(channel, Currency.getInstance(currency)))
    }

    private val channels = listOf(
        parser("Your payment of € \$AMOUNT to \$MERCHANT has been successfully processed."),
        parser("Your refund of € \$AMOUNT from \$MERCHANT has been successfully processed.", TransactionType.REFUND),
    )

    private fun parse(text: String) = channels.firstNotNullOfOrNull { it.parse(text) }

    @Test
    fun `GEL payment on one or several lines excludes the balance and timestamp`() {
        val payment = parser("Payment: \$AMOUNT GEL Card N ****8844 \$MERCHANT Balance: .*", currency = "GEL")
        val message = """
            Payment: 1144.00 GEL
            Card N ****8844
            p/e andrii ivanov>Batumi
            Balance: 1122.03 GEL
            22/12/2026 00:43:43
        """.trimIndent()

        for (text in listOf(message.replace('\n', ' '), message)) {
            val item = listOf(payment).recognize(text).single().parsed
            assertEquals(TransactionType.EXPENSE, item.type)
            assertDecimalsEqual(BigDecimal("1144.00"), item.amount)
            assertEquals(Currency.getInstance("GEL"), item.currency)
            assertEquals("p/e andrii ivanov>Batumi", item.merchant)
        }
    }

    @Test
    fun `RUB purchase keeps merchant asterisks and reads the comma amount before the balance`() {
        val message = "Покупка, карта *1234. 5402,10 RUB. YANDEX*4141*GO. Доступно 111222,23 RUB"
        val literal = parser("Покупка, карта 1234. \$AMOUNT RUB. \$MERCHANT. Доступно . RUB", currency = "RUB")
        assertNull(literal.parse(message))

        val purchase = parser("Покупка, карта *1234. \$AMOUNT RUB. \$MERCHANT. Доступно .* RUB", currency = "RUB")
        val item = listOf(purchase).recognize(message).single().parsed
        assertEquals(TransactionType.EXPENSE, item.type)
        assertDecimalsEqual(BigDecimal("5402.10"), item.amount)
        assertEquals(Currency.getInstance("RUB"), item.currency)
        assertEquals("YANDEX*4141*GO", item.merchant)
    }

    @Test
    fun `all card patterns match literal digits punctuation and currency without a space`() {
        val patterns = listOf(
            "*3752 Успешная оплата по СБП \$AMOUNTRUB .*",
            "*9890 Оплата YANDEX: \$AMOUNTRUB .*",
            "*9890 Оплата PAY.MTS.RU: \$AMOUNTRUB .*",
        )
        for (pattern in patterns) {
            val parser = parser(pattern, currency = "RUB")
            val message = pattern.replace("\$AMOUNT", "1\u202f234,56").replace(".*", "Баланс 12 RUB")
            val draft = checkNotNull(parser.parse(message))
            assertDecimalsEqual(BigDecimal("1234.56"), draft.amount)
            assertEquals("", draft.merchant)
            assertEquals(Currency.getInstance("RUB"), draft.currency)
            assertNull(parser.parse(message.drop(1)))
            assertNull(parser.parse(message.replaceFirst("*", "*0")))
            assertNull(parser.parse(message.replace("RUB", "EUR")))
            assertEquals("10", parser.parse(message.replace(" 1\u202f234,56", "10"))?.amount?.toPlainString())
        }
        assertNull(parser(patterns.last()).parse("*9890 Оплата PAYxMTSxRU: 10RUB OK"))
    }

    @Test
    fun `only one amount and at most one merchant placeholder are allowed`() {
        for (pattern in listOf("", ".*", "\$amount", "\$AMOUNT \$AMOUNT", "\$MERCHANT \$AMOUNT \$MERCHANT")) {
            assertEquals(false, BankNotificationParser.validPattern(pattern))
        }
        val parser = parser(".* card (1) \$AMOUNT to \$MERCHANT on .*")
        val item = checkNotNull(parser.parse("Today card (1) 23.45 to A+B on Monday"))
        assertEquals("A+B", item.merchant)
        assertNull(parser.parse("Today card 1 23.45 to A+B on Monday"))
    }

    @Test
    fun `payments preserve the full merchant name including spaces and asterisks`() {
        assertParsed(
            "Your payment of €30.48 to LEDO has been successfully processed.",
            TransactionType.EXPENSE,
            "30.48",
            "LEDO",
        )
        assertParsed(
            "Your payment of €113.04 to Aral Tankstelle has been successfully processed.",
            TransactionType.EXPENSE,
            "113.04",
            "Aral Tankstelle",
        )
        assertParsed(
            "Your payment of €2.90 to AMAZON has been successfully processed.",
            TransactionType.EXPENSE,
            "2.90",
            "AMAZON",
        )
        assertParsed(
            "Your payment of €5.90 to PAYPAL *EASYPARK has been successfully processed.",
            TransactionType.EXPENSE,
            "5.90",
            "PAYPAL *EASYPARK",
        )
    }

    @Test
    fun `refunds have their own type and a positive amount`() {
        assertParsed(
            "Your refund of €2.90 from AMAZON has been successfully processed.",
            TransactionType.REFUND,
            "2.90",
            "AMAZON",
        )
        assertParsed(
            "Your refund of €1.00 from PAYPAL *EBAY DE has been successfully processed.",
            TransactionType.REFUND,
            "1.00",
            "PAYPAL *EBAY DE",
        )
    }

    @Test
    fun `a missing final period is accepted for payments and refunds`() {
        assertParsed(
            "Your payment of €30.48 to LEDO has been successfully processed",
            TransactionType.EXPENSE,
            "30.48",
            "LEDO",
        )
        assertParsed(
            "Your refund of €1.00 from PAYPAL *EBAY DE has been successfully processed",
            TransactionType.REFUND,
            "1.00",
            "PAYPAL *EBAY DE",
        )
    }

    @Test
    fun `English grouping and non-breaking spaces are accepted without losing cents`() {
        assertParsed(
            "  Your payment of €\u00A09,007,199,254,740,993.19 to Café\u202FCentral has been successfully processed.  ",
            TransactionType.EXPENSE,
            "9007199254740993.19",
            "Café Central",
        )
    }

    @Test
    fun `invalid amounts are rejected without rounding`() {
        val invalidAmounts = listOf(
            "0.00", "-1.00", "+1.00", "0.005", "1.0055", "1,2345", "12,34.56", "12.34,56", "1,234.567", "1.234.56", "1.234,567",
            "1'23.50", "1'2345", "1,23,45.00", "1e2", "9".repeat(21) + ".00",
        )
        for (amount in invalidAmounts) {
            val text = "Your payment of €$amount to LEDO has been successfully processed."
            assertNull(amount, parse(text))
        }
    }

    @Test
    fun `only complete successful euro payments and refunds are recognized`() {
        val payment = "Your payment of €30.48 to LEDO has been successfully processed."
        val unsupported = listOf(
            "",
            "Your payment of €30.48 to LEDO has been declined",
            "Your payment of €30.48 to LEDO is pending",
            "Your payment of €30.48 to LEDO",
            "Your payment of €30.48 to    has been successfully processed.",
            "Your payment of £30.48 to LEDO has been successfully processed.",
            "Your transfer of €30.48 to LEDO has been successfully processed.",
            "Your refund of €2.90 to AMAZON has been successfully processed.",
            "Your payment of €2.90 from AMAZON has been successfully processed.",
            "Reminder: $payment",
        )
        for (text in unsupported) {
            assertNull(text, parse(text))
        }
    }

    @Test
    fun `a summary of multiple transactions is not a single payment`() {
        val payment = "Your payment of €30.48 to LEDO has been successfully processed."
        val refund = "Your refund of €1.00 from PAYPAL *EBAY DE has been successfully processed."
        for (separator in listOf(" ", "\n")) {
            assertEquals(listOf("LEDO", "PAYPAL *EBAY DE"), channels.recognize("$payment$separator$refund").map { it.parsed.merchant })
        }
        assertNull(parse("Your payment of €2.90 to AMAZON has been declined. $payment"))
    }

    @Test
    fun `thousands separators of different countries are accepted`() {
        val amounts = mapOf(
            "1234" to listOf("1234", "1,234", "1.234", "1'234", "1’234", "1 234", "1\u00A0234", "1\u202F234"),
            "1234.5" to listOf("1234.5", "1234,5", "1,234.5", "1.234,5", "1 234,5"),
            "1234.56" to listOf("1234.56", "1234,56", "1,234.56", "1.234,56", "1'234.56", "1’234.56", "1'234,56", "1 234,56", "1 234.56"),
            "1234567.89" to listOf("1,234,567.89", "1.234.567,89", "1'234'567.89", "1 234 567,89", "12,34,567.89"),
            "123456" to listOf("123,456", "123.456", "1,23,456", "123'456", "123 456"),
        )
        val payment = parser("Paid \$AMOUNT EUR to \$MERCHANT on .*")
        for ((expected, variants) in amounts) {
            for (amount in variants) {
                val item = checkNotNull(payment.parse("Paid $amount EUR to LEDO on Monday")) { amount }
                assertDecimalsEqual(BigDecimal(expected), item.amount)
                assertEquals("LEDO", item.merchant)
            }
        }
    }

    @Test
    fun `three digits after a separator are ambiguous in currencies with three decimals`() {
        val payment = parser("Paid \$AMOUNT KWD .*", currency = "KWD")
        for (amount in listOf("5.250", "5,250", "1,234.567")) assertNull(amount, payment.parse("Paid $amount KWD today"))
        for (amount in listOf("1234.50", "1,234.50", "1 234.50")) {
            assertDecimalsEqual(BigDecimal("1234.50"), checkNotNull(payment.parse("Paid $amount KWD today")) { amount }.amount)
        }
    }

    @Test
    fun `a chosen decimal separator is never taken for thousands`() {
        val valid = mapOf(
            DecimalSeparator.DOT to mapOf(
                "1234.56" to listOf("1234.56", "1,234.56", "1 234.56", "1'234.56"),
                "1234" to listOf("1234", "1,234", "1 234", "1'234"),
            ),
            DecimalSeparator.COMMA to mapOf(
                "1234.56" to listOf("1234,56", "1.234,56", "1 234,56", "1’234,56"),
                "1234" to listOf("1234", "1.234", "1 234", "1'234"),
            ),
        )
        val invalid = mapOf(
            DecimalSeparator.DOT to listOf("1.234", "12,50", "1234,56", "1.234,56", "1 234,56"),
            DecimalSeparator.COMMA to listOf("1,234", "12.50", "1234.56", "1,234.56", "1 234.56"),
        )
        for ((separator, amounts) in valid) {
            // The choice also removes the doubt about currencies with three decimals.
            for (currency in listOf("EUR", "KWD")) {
                val payment = parser("Paid \$AMOUNT $currency", currency = currency, separator = separator)
                for ((expected, variants) in amounts) {
                    for (amount in variants) {
                        val item = checkNotNull(payment.parse("Paid $amount $currency today")) { "$separator $amount" }
                        assertDecimalsEqual(BigDecimal(expected), item.amount)
                    }
                }
                for (amount in invalid.getValue(separator)) assertNull("$separator $amount", payment.parse("Paid $amount $currency today"))
            }
        }
    }

    @Test
    fun `a chosen decimal separator skips an exchange rate with three decimals`() {
        val text = "Обмен 100 USD по курсу 92.345 RUB на 9234.50 RUB"
        val amounts = listOf(DecimalSeparator.AUTO, DecimalSeparator.DOT)
            .map { parser("Обмен .* \$AMOUNT RUB", currency = "RUB", separator = it).parse(text)?.amount?.toPlainString() }
        assertEquals(listOf("92345", "9234.50"), amounts)
    }

    @Test
    fun `another payment with thousands in the merchant is rejected`() {
        val payment = parser("Payment € \$AMOUNT to \$MERCHANT done")
        for (amount in listOf("5.00", "1.234,56", "1,234.56", "1 234,56", "1'234.56")) {
            assertNull(amount, payment.parse("Payment €1.00 to A, €$amount to B done"))
            assertNull(amount, payment.parse("Payment €1.00 to A, €${amount}к B done"))
        }
    }

    private fun assertParsed(text: String, type: TransactionType, amount: String, merchant: String) {
        val (actualType, actualAmount, currency, actualMerchant) =
            checkNotNull(parse(text)) { "Expected a transaction for $merchant" }
        assertEquals(type, actualType)
        assertDecimalsEqual(BigDecimal(amount), actualAmount)
        assertEquals(Currency.getInstance("EUR"), currency)
        assertEquals(merchant, actualMerchant)
    }
}
