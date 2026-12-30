package ru.glockapps.whereismymoney.model.database

import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json
import kotlinx.serialization.SerializationException
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.glockapps.whereismymoney.model.api.FxRateData
import ru.glockapps.whereismymoney.model.database.dao.applyToBalances
import ru.glockapps.whereismymoney.model.database.entities.FxRate
import ru.glockapps.whereismymoney.model.database.entities.Transaction
import ru.glockapps.whereismymoney.model.enums.transaction.TransactionType
import ru.glockapps.whereismymoney.testing.assertDecimalsEqual
import ru.glockapps.whereismymoney.testing.DatabaseTest
import java.math.BigDecimal
import java.time.LocalDate
import java.util.Currency

class DecimalStorageTest : DatabaseTest() {
    @Test
    fun `small balance changes survive beyond binary precision and can be reversed`() = dbTest {
        val start = BigDecimal("9007199254740993.01")
        insertAccount(id = 1, balance = start)
        val expense = Transaction(accountId = 1, sourceAmount = BigDecimal("0.01"))
        val dao = db.accountDao()
        repeat(3) { dao.applyToBalances(expense) }
        assertDecimalsEqual(BigDecimal("9007199254740992.98"), balanceOf(1))
        repeat(3) { dao.applyToBalances(expense, -1) }
        assertDecimalsEqual(start, balanceOf(1))
    }

    @Test
    fun `API bounds token length and expanded digits even for short exponents`() {
        fun decode(token: String) = Json.decodeFromString<FxRateData>(
            """{"date":"2026-01-01","base":"USD","quote":"EUR","rate":$token}"""
        ).rate

        assertDecimalsEqual(BigDecimal("1E-32"), decode("1e-32"))
        assertDecimalsEqual(BigDecimal("1E19"), decode("1e19"))
        for (token in listOf("1e-33", "1e20", "1e2147483647", "1e-2147483647", "1e" + "0".repeat(64))) {
            val error = runCatching { decode(token) }.exceptionOrNull()
            assertTrue("Unexpected result for $token", error is SerializationException)
        }
    }

    @Test
    fun `JSON and Room preserve rate digits and statistics sum before rounding`() = dbTest {
        val usd = Currency.getInstance("USD")
        val eur = Currency.getInstance("EUR")
        val rate = Json.decodeFromString<FxRateData>(
            """{"date":"2026-01-01","base":"USD","quote":"EUR","rate":1.234567890123456789e-1}"""
        ).rate
        assertDecimalsEqual(BigDecimal("0.1234567890123456789"), rate)
        db.fxRateDao().insert(FxRate(baseCcy = usd, targetCcy = eur, rate = rate))
        insertAccount(id = 1, currency = usd)
        insertCategory(id = 1)
        insertCategory(id = 2, parentCategoryId = 1)
        val expense = Transaction(id = 1, accountId = 1, sourceCurrency = usd, categoryId = 2,
            sourceAmount = BigDecimal("0.10"))
        insertTransaction(expense)
        insertTransaction(expense.copy(id = 2, categoryId = 1, sourceAmount = BigDecimal("0.20")))
        insertTransaction(expense.copy(id = 3, type = TransactionType.REFUND, sourceAmount = BigDecimal("0.25")))
        val today = LocalDate.now()
        val totals = db.categoryDao().selectParentCategoriesWithSummary(today, today, false).first()
        assertDecimalsEqual(BigDecimal("0.006172839450617283945"), totals.values.single())
    }

    @Test
    fun `transfer and its reversal balance both accounts exactly`() = dbTest {
        insertAccount(id = 1, balance = BigDecimal("0.30"))
        insertAccount(id = 2, balance = BigDecimal("-0.21"), currency = Currency.getInstance("USD"))
        val transfer = Transaction(
            type = TransactionType.TRANSFER,
            accountId = 1,
            targetAccountId = 2,
            sourceAmount = BigDecimal("0.10"),
            targetAmount = BigDecimal("0.07"),
            targetCurrency = Currency.getInstance("USD"),
        )
        repeat(3) { db.accountDao().applyToBalances(transfer) }
        assertDecimalsEqual(BigDecimal.ZERO, balanceOf(1))
        assertDecimalsEqual(BigDecimal.ZERO, balanceOf(2))
        repeat(3) { db.accountDao().applyToBalances(transfer, -1) }
        assertDecimalsEqual(BigDecimal("0.30"), balanceOf(1))
        assertDecimalsEqual(BigDecimal("-0.21"), balanceOf(2))
    }

    @Test
    fun `balance keeps the third decimal when the main currency has two`() = dbTest {
        insertAccount(id = 1, balance = BigDecimal("1.235"), currency = Currency.getInstance("KWD"))
        val expense = Transaction(accountId = 1, sourceAmount = BigDecimal("0.01"))
        db.accountDao().applyToBalances(expense)
        assertDecimalsEqual(BigDecimal("1.225"), balanceOf(1))
        db.accountDao().applyToBalances(expense, -1)
        assertDecimalsEqual(BigDecimal("1.235"), balanceOf(1))
    }
}
