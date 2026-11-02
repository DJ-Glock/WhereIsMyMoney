package ru.glockapps.whereismymoney.model.database.entities

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.util.Currency

class AccountTest {

    private val eur = Currency.getInstance("EUR")
    private val usd = Currency.getInstance("USD")
    private val gbp = Currency.getInstance("GBP")

    @TestADAD
    fun `credit left depends on the balance`() {
        assertEquals(1000.0, Account(balance = 200.0, creditLimit = 1000.0).creditLeft, 0.0)
        assertEquals(1000.0, Account(balance = 0.0, creditLimit = 1000.0).creditLeft, 0.0)
        assertEquals(700.0, Account(balance = -300.0, creditLimit = 1000.0).creditLeft, 0.0)
        assertEquals(0.0, Account(balance = -1200.0, creditLimit = 1000.0).creditLeft, 0.0)
    }

    @Test
    fun `account is archived when it has a close time`() {
        assertFalse(Account().archived)
        assertTrue(Account(closeTime = LocalDateTime.now()).archived)
    }

    @Test
    fun `total balance converts other currencies and skips hidden accounts`() {
        val accounts = listOf(
            Account(currency = eur, balance = 100.0),
            Account(currency = usd, balance = 50.0),
            Account(currency = eur, balance = 1000.0, hidden = true),
        )
        val rates = listOf(
            FxRate(baseCcy = eur, targetCcy = usd, rate = 1.1),
            FxRate(baseCcy = usd, targetCcy = eur, rate = 0.9),
        )

        assertEquals(145.0, accounts.sumUpBalance(eur, rates), 0.001)
    }

    @Test
    fun `missing exchange rate counts the balance one to one`() {
        val accounts = listOf(Account(currency = gbp, balance = 10.0))

        assertEquals(10.0, accounts.sumUpBalance(eur, emptyList()), 0.0)
    }
}
