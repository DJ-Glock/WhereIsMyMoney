package ru.glockapps.whereismymoney.screens.scheduled

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.glockapps.whereismymoney.model.database.entities.FxRate
import ru.glockapps.whereismymoney.model.database.entities.ScheduledTransaction
import ru.glockapps.whereismymoney.model.database.entities.Settings
import ru.glockapps.whereismymoney.model.database.entities.isLastOccurrence
import ru.glockapps.whereismymoney.model.database.entities.nextOccurrence
import ru.glockapps.whereismymoney.model.database.entities.occurrences
import ru.glockapps.whereismymoney.model.enums.transaction.HolidayStrategy
import ru.glockapps.whereismymoney.model.enums.transaction.IntervalType
import ru.glockapps.whereismymoney.model.enums.transaction.TransactionType
import ru.glockapps.whereismymoney.testing.assertDecimalMapsEqual
import ru.glockapps.whereismymoney.testing.assertDecimalsEqual
import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth
import java.util.Currency

class ScheduledMonthTest {

    private val july = YearMonth.of(2027, 7)

    private fun scheduled(
        date: LocalDate,
        type: TransactionType = TransactionType.EXPENSE,
        amount: BigDecimal = BigDecimal("10"),
        intervalType: IntervalType = IntervalType.MONTH,
        interval: Int = 1,
        count: Int = 0,
        holidayStrategy: HolidayStrategy = HolidayStrategy.SAME_DAY,
    ) = ScheduledTransaction(
        type = type,
        sourceAmount = amount,
        plannedNextDate = date,
        realNextDate = date,
        intervalType = intervalType,
        interval = interval,
        count = count,
        holidayStrategy = holidayStrategy,
    )

    private val signedAmount: (ScheduledTransaction) -> BigDecimal? = {
        when (it.type) {
            TransactionType.INCOME -> it.sourceAmount
            TransactionType.EXPENSE -> -it.sourceAmount
            else -> null
        }
    }

    private fun month(
        month: YearMonth,
        balance: BigDecimal = BigDecimal.ZERO,
        vararg transactions: ScheduledTransaction,
    ) = scheduledMonth(transactions.toList(), month, balance, signedAmount) { signedAmount(it) ?: BigDecimal.ZERO }

    // region Occurrences

    @Test
    fun `occurrences follow the same rules as confirming and return to the planned day`() {
        val transaction = scheduled(LocalDate.of(2027, 1, 31))

        val dates = transaction.occurrences(until = LocalDate.of(2027, 4, 30)).map { it.plannedNextDate }.toList()

        assertEquals(
            listOf(
                LocalDate.of(2027, 1, 31),
                LocalDate.of(2027, 2, 28),
                LocalDate.of(2027, 3, 31),
                LocalDate.of(2027, 4, 30),
            ),
            dates,
        )
        assertEquals(transaction.nextOccurrence(), transaction.occurrences(LocalDate.of(2027, 2, 28)).last())
    }

    @Test
    fun `only one-off and final occurrences have no repeat interval`() {
        val first = july.atDay(1)
        val once = scheduled(first, count = 1)
        val ongoing = scheduled(first, count = 0)
        val series = scheduled(first, type = TransactionType.TRANSFER, intervalType = IntervalType.DAY, count = 2)
        val calendar = month(july, BigDecimal.ZERO, series)

        assertTrue(once.isLastOccurrence)
        assertFalse(ongoing.isLastOccurrence)
        assertFalse(calendar.transactionsByDate.getValue(first).single().isLastOccurrence)
        assertTrue(calendar.transactionsByDate.getValue(first.plusDays(1)).single().isLastOccurrence)
    }

    @Test
    fun `occurrences end when the count is over`() {
        val transaction = scheduled(LocalDate.of(2027, 1, 10), count = 2)

        assertEquals(2, transaction.occurrences(until = LocalDate.of(2030, 1, 1)).count())
    }

    @Test
    fun `occurrences don't loop forever when the date doesn't move`() {
        val transaction = scheduled(LocalDate.of(2027, 1, 10), interval = 0)

        assertEquals(1, transaction.occurrences(until = LocalDate.of(2030, 1, 1)).count())
    }

    // endregion

    // region Month

    @Test
    fun `month has daily totals, incomes and expenses, transfers are not counted`() {
        val result = month(
            july,
            BigDecimal.ZERO,
            scheduled(LocalDate.of(2027, 7, 5), amount = BigDecimal("40"), count = 1),
            scheduled(LocalDate.of(2027, 7, 5), type = TransactionType.INCOME, amount = BigDecimal("1000")),
            scheduled(LocalDate.of(2027, 7, 10), type = TransactionType.TRANSFER, amount = BigDecimal("300")),
        )

        assertDecimalMapsEqual(mapOf(LocalDate.of(2027, 7, 5) to BigDecimal("960")), result.dayTotals)
        assertDecimalsEqual(BigDecimal("1000"), result.income)
        assertDecimalsEqual(BigDecimal("40"), result.expense)
    }

    @Test
    fun `calendar keeps every occurrence moved onto the same working day`() {
        val friday = july.atDay(2)
        val series = scheduled(
            friday,
            intervalType = IntervalType.DAY,
            count = 4,
            holidayStrategy = HolidayStrategy.NEXT_WORKING_DAY,
        )
        val result = month(july, BigDecimal.ZERO, series)
        val monday = friday.plusDays(3)
        val payments = result.transactionsByDate.getValue(monday)
        assertEquals(listOf(3, 4, 5), payments.map { it.plannedNextDate.dayOfMonth })
        assertEquals(listOf(monday), payments.map { it.realNextDate }.distinct())
        assertDecimalsEqual(BigDecimal("-30"), result.dayTotals.getValue(monday))
        assertNull(result.transactionsByDate[friday.plusDays(1)])
    }

    @Test
    fun `weekly transaction repeats inside the month`() {
        val result = month(july, BigDecimal.ZERO, scheduled(LocalDate.of(2027, 7, 1), intervalType = IntervalType.WEEK))

        assertEquals(listOf(1, 8, 15, 22, 29), result.dayTotals.keys.map { it.dayOfMonth }.sorted())
        assertDecimalsEqual(BigDecimal("50"), result.expense)
    }

    @Test
    fun `occurrence moved to the previous working day of the month is shown in the month`() {
        // August 1, 2027, is Sunday, so it moves to Thursday, July 30
        val transaction = scheduled(
            LocalDate.of(2027, 7, 1),
            amount = BigDecimal("20"),
            holidayStrategy = HolidayStrategy.PREVIOUS_WORKING_DAY,
        )

        val julyResult = month(july, BigDecimal.ZERO, transaction)
        val augustResult = month(july.plusMonths(1), BigDecimal.ZERO, transaction)

        assertEquals(setOf(LocalDate.of(2027, 7, 1), LocalDate.of(2027, 7, 30)), julyResult.dayTotals.keys)
        assertDecimalsEqual(BigDecimal("40"), julyResult.expense)
        assertDecimalsEqual(BigDecimal.ZERO, augustResult.expense)
    }

    @Test
    fun `a working Saturday stays in the forecast month while Sunday moves to Monday`() {
        val saturday = july.atEndOfMonth()
        val payment = scheduled(
            saturday,
            count = 2,
            intervalType = IntervalType.DAY,
            holidayStrategy = HolidayStrategy.NEXT_WORKING_DAY,
        )
        val result = scheduledMonth(
            transactions = listOf(payment),
            month = july,
            balance = BigDecimal("100"),
            signedAmount = signedAmount,
            holidaysByAccount = mapOf(payment.accountId to mapOf(saturday to false)),
            balanceChange = { -it.sourceAmount },
        )
        assertEquals(setOf(saturday), result.dayTotals.keys)
        assertDecimalsEqual(BigDecimal("90"), result.forecastBalance)
    }

    @Test
    fun `a January payment can move more than two days back into December`() {
        val december = YearMonth.of(2026, 12)
        val payment = scheduled(
            LocalDate.of(2026, 12, 4),
            count = 2,
            holidayStrategy = HolidayStrategy.PREVIOUS_WORKING_DAY,
        )
        val holidays = mapOf(LocalDate.of(2027, 1, 1) to true, LocalDate.of(2027, 1, 4) to true)
        fun forecast(month: YearMonth) = scheduledMonth(
            transactions = listOf(payment),
            month = month,
            balance = BigDecimal("100"),
            signedAmount = signedAmount,
            holidaysByAccount = mapOf(payment.accountId to holidays),
            balanceChange = { -it.sourceAmount },
        )

        val result = forecast(december)
        assertEquals(setOf(december.atDay(4), december.atEndOfMonth()), result.dayTotals.keys)
        assertDecimalsEqual(BigDecimal("80"), result.forecastBalance)
        assertEquals(emptyMap<LocalDate, BigDecimal>(), forecast(december.plusMonths(1)).dayTotals)
    }

    @Test
    fun `forecast adds all occurrences up to the end of the month, including overdue ones`() {
        val salary = scheduled(LocalDate.of(2027, 7, 15), type = TransactionType.INCOME, amount = BigDecimal("500"))
        val overdue = scheduled(LocalDate.of(2027, 6, 20), amount = BigDecimal("100"), count = 1)

        val julyResult = month(july, BigDecimal("1000"), salary, overdue)
        val augustResult = month(july.plusMonths(1), BigDecimal("1000"), salary, overdue)

        assertDecimalsEqual(BigDecimal("500"), julyResult.income)
        assertDecimalsEqual(BigDecimal.ZERO, julyResult.expense)
        assertDecimalsEqual(BigDecimal("1400"), julyResult.forecastBalance)
        // Next month continues from the forecast of the previous one
        assertDecimalsEqual(julyResult.forecastBalance + BigDecimal("500"), augustResult.forecastBalance)
    }

    @Test
    fun `forecast uses balance changes, the month shows only incomes and expenses`() {
        val transfer =
            scheduled(LocalDate.of(2027, 7, 10), type = TransactionType.TRANSFER, amount = BigDecimal("300"), count = 1)

        val result = scheduledMonth(listOf(transfer), july, BigDecimal("1000"), signedAmount) { -it.sourceAmount }

        assertEquals(emptyMap<LocalDate, BigDecimal>(), result.dayTotals)
        assertDecimalsEqual(BigDecimal.ZERO, result.expense)
        assertDecimalsEqual(BigDecimal("700"), result.forecastBalance)
    }

    @Test
    fun `month without scheduled transactions keeps the balance`() {
        val result = month(july, BigDecimal("250"))

        assertEquals(emptyMap<LocalDate, BigDecimal>(), result.dayTotals)
        assertDecimalsEqual(BigDecimal("250"), result.forecastBalance)
    }

    // endregion

    @Test
    fun `signed amount converts to the default currency and skips transfers`() {
        val usd = Currency.getInstance("USD")
        val eur = Currency.getInstance("EUR")
        val gbp = Currency.getInstance("GBP")
        val state = ScheduledState(
            settings = Settings(defaultCurrency = eur),
            fxRates = listOf(FxRate(baseCcy = usd, targetCcy = eur, rate = BigDecimal("0.9"))),
        )

        val inUsd = ScheduledTransaction(sourceAmount = BigDecimal("100"), sourceCurrency = usd)
        assertDecimalsEqual(-BigDecimal("90"), state.signedAmount(inUsd)!!)
        assertDecimalsEqual(
            BigDecimal("100"),
            state.signedAmount(
                ScheduledTransaction(
                    type = TransactionType.INCOME,
                    sourceAmount = BigDecimal("100"),
                    sourceCurrency = eur,
                ),
            )!!,
        )
        // Missing rate counts 1:1 (intended behavior)
        val inGbp = ScheduledTransaction(sourceAmount = BigDecimal("100"), sourceCurrency = gbp)
        assertDecimalsEqual(-BigDecimal("100"), state.signedAmount(inGbp)!!)
        assertNull(
            state.signedAmount(
                ScheduledTransaction(
                    type = TransactionType.TRANSFER,
                    sourceAmount = BigDecimal("100"),
                ),
            ),
        )
    }

    @Test
    fun `only visible accounts change the forecast`() {
        val usd = Currency.getInstance("USD")
        val eur = Currency.getInstance("EUR")
        val state = ScheduledState(
            settings = Settings(defaultCurrency = eur),
            fxRates = listOf(FxRate(baseCcy = usd, targetCcy = eur, rate = BigDecimal("0.9"))),
        )
        val visible = setOf(1, 2)
        val hiddenAccountId = 3
        fun transfer(from: Int, to: Int) = ScheduledTransaction(
            accountId = from,
            targetAccountId = to,
            type = TransactionType.TRANSFER,
            sourceAmount = BigDecimal("100"),
            sourceCurrency = eur,
            targetAmount = BigDecimal("120"),
            targetCurrency = usd,
        )

        val incomeOfHidden =
            ScheduledTransaction(
                accountId = hiddenAccountId,
                type = TransactionType.INCOME,
                sourceAmount = BigDecimal("50"),
            )

        assertNull(state.visibleSignedAmount(incomeOfHidden, visible))
        assertDecimalsEqual(BigDecimal.ZERO, state.visibleBalanceChange(incomeOfHidden, visible))
        assertDecimalsEqual(-BigDecimal("100"), state.visibleBalanceChange(transfer(1, hiddenAccountId), visible))
        assertDecimalsEqual(BigDecimal("108"), state.visibleBalanceChange(transfer(hiddenAccountId, 2), visible))
        // Between visible accounts only the exchange difference is left: -100 EUR + 120 USD * 0.9
        assertDecimalsEqual(BigDecimal("8"), state.visibleBalanceChange(transfer(1, 2), visible))
    }
}
