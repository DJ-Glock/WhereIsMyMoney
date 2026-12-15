package ru.glockapps.whereismymoney.model.database.entities

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.glockapps.whereismymoney.testing.assertDecimalsEqual
import java.math.BigDecimal
import java.time.LocalDateTime
import java.util.Currency

class AccountTest {

    private val eur = Currency.getInstance("EUR")
    private val usd = Currency.getInstance("USD")
    private val gbp = Currency.getInstance("GBP")

    @Test
    fun `credit left depends on the balance`() {
        assertDecimalsEqual(BigDecimal("1000"), Account(balance = BigDecimal("200"), creditLimit = BigDecimal("1000")).creditLeft)
        assertDecimalsEqual(BigDecimal("1000"), Account(balance = BigDecimal.ZERO, creditLimit = BigDecimal("1000")).creditLeft)
        assertDecimalsEqual(BigDecimal("700"), Account(balance = -BigDecimal("300"), creditLimit = BigDecimal("1000")).creditLeft)
        assertDecimalsEqual(BigDecimal.ZERO, Account(balance = -BigDecimal("1200"), creditLimit = BigDecimal("1000")).creditLeft)
    }

    @Test
    fun `account is archived when it has a close time`() {
        assertFalse(Account().archived)
        assertTrue(Account(closeTime = LocalDateTime.now()).archived)
    }

    @Test
    fun `total balance converts other currencies and skips hidden accounts`() {
        val accounts = listOf(
            Account(currency = eur, balance = BigDecimal("100")),
            Account(currency = usd, balance = BigDecimal("50")),
            Account(currency = eur, balance = BigDecimal("1000"), hidden = true),
        )
        val rates = listOf(
            FxRate(baseCcy = eur, targetCcy = usd, rate = BigDecimal("1.1")),
            FxRate(baseCcy = usd, targetCcy = eur, rate = BigDecimal("0.9")),
        )

        assertDecimalsEqual(BigDecimal("145"), accounts.sumUpBalance(eur, rates))
    }

    @Test
    fun `missing exchange rate counts the balance one to one`() {
        val accounts = listOf(Account(currency = gbp, balance = BigDecimal("10")))

        assertDecimalsEqual(BigDecimal("10"), accounts.sumUpBalance(eur, emptyList()))
    }
}
