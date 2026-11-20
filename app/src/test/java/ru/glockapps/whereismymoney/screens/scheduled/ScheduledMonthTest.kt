package ru.glockapps.whereismymoney.screens.scheduled

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import ru.glockapps.whereismymoney.model.database.entities.FxRate
import ru.glockapps.whereismymoney.model.database.entities.ScheduledTransaction
import ru.glockapps.whereismymoney.model.database.entities.Settings
import ru.glockapps.whereismymoney.model.database.entities.nextOccurrence
import ru.glockapps.whereismymoney.model.database.entities.occurrences
import ru.glockapps.whereismymoney.model.enums.transaction.HolidayStrategy
import ru.glockapps.whereismymoney.model.enums.transaction.IntervalType
import ru.glockapps.whereismymoney.model.enums.transaction.TransactionType
import java.time.LocalDate
import java.time.YearMonth
import java.util.Currency

class ScheduledMonthTest {

    private val july = YearMonth.of(2027, 7)

    private fun scheduled(
        date: LocalDate,
        type: TransactionType = TransactionType.EXPENSE,
        amount: Double = 10.0,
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

    private val signedAmount: (ScheduledTransaction) -> Double? = {
        when (it.type) {
            TransactionType.INCOME -> it.sourceAmount
            TransactionType.EXPENSE -> -it.sourceAmount
            else -> null
        }
    }

    private fun month(month: YearMonth, balance: Double = 0.0, vararg transactions: ScheduledTransaction) =
        scheduledMonth(transactions.toList(), month, balance, signedAmount) { signedAmount(it) ?: 0.0 }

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
            0.0,
            scheduled(LocalDate.of(2027, 7, 5), amount = 40.0, count = 1),
            scheduled(LocalDate.of(2027, 7, 5), type = TransactionType.INCOME, amount = 1000.0),
            scheduled(LocalDate.of(2027, 7, 10), type = TransactionType.TRANSFER, amount = 300.0),
        )

        assertEquals(mapOf(LocalDate.of(2027, 7, 5) to 960.0), result.dayTotals)
        assertEquals(1000.0, result.income, 0.0)
        assertEquals(40.0, result.expense, 0.0)
    }

    @Test
    fun `weekly transaction repeats inside the month`() {
        val result = month(july, 0.0, scheduled(LocalDate.of(2027, 7, 1), intervalType = IntervalType.WEEK))

        assertEquals(listOf(1, 8, 15, 22, 29), result.dayTotals.keys.map { it.dayOfMonth }.sorted())
        assertEquals(50.0, result.expense, 0.0)
    }

    @Test
    fun `occurrence moved to the previous working day of the month is shown in the month`() {
        // August 1, 2027 is Sunday, so it moves to Friday, July 30
        val transaction = scheduled(
            LocalDate.of(2027, 7, 1),
            amount = 20.0,
            holidayStrategy = HolidayStrategy.PREVIOUS_WORKING_DAY,
        )

        val julyResult = month(july, 0.0, transaction)
        val augustResult = month(july.plusMonths(1), 0.0, transaction)

        assertEquals(setOf(LocalDate.of(2027, 7, 1), LocalDate.of(2027, 7, 30)), julyResult.dayTotals.keys)
        assertEquals(40.0, julyResult.expense, 0.0)
        assertEquals(0.0, augustResult.expense, 0.0)
    }

    @Test
    fun `forecast adds all occurrences up to the end of the month, including overdue ones`() {
        val salary = scheduled(LocalDate.of(2027, 7, 15), type = TransactionType.INCOME, amount = 500.0)
        val overdue = scheduled(LocalDate.of(2027, 6, 20), amount = 100.0, count = 1)

        val julyResult = month(july, 1000.0, salary, overdue)
        val augustResult = month(july.plusMonths(1), 1000.0, salary, overdue)

        assertEquals(500.0, julyResult.income, 0.0)
        assertEquals(0.0, julyResult.expense, 0.0)
        assertEquals(1400.0, julyResult.forecastBalance, 0.0)
        // Next month continues from the forecast of the previous one
        assertEquals(julyResult.forecastBalance + 500.0, augustResult.forecastBalance, 0.0)
    }

    @Test
    fun `forecast uses balance changes, the month shows only incomes and expenses`() {
        val transfer = scheduled(LocalDate.of(2027, 7, 10), type = TransactionType.TRANSFER, amount = 300.0, count = 1)

        val result = scheduledMonth(listOf(transfer), july, 1000.0, signedAmount) { -it.sourceAmount }

        assertEquals(emptyMap<LocalDate, Double>(), result.dayTotals)
        assertEquals(0.0, result.expense, 0.0)
        assertEquals(700.0, result.forecastBalance, 0.0)
    }

    @Test
    fun `month without scheduled transactions keeps the balance`() {
        val result = month(july, 250.0)

        assertEquals(emptyMap<LocalDate, Double>(), result.dayTotals)
        assertEquals(250.0, result.forecastBalance, 0.0)
    }

    // endregion

    @Test
    fun `signed amount converts to the default currency and skips transfers`() {
        val usd = Currency.getInstance("USD")
        val eur = Currency.getInstance("EUR")
        val gbp = Currency.getInstance("GBP")
        val state = ScheduledState(
            settings = Settings(defaultCurrency = eur),
            fxRates = listOf(FxRate(baseCcy = usd, targetCcy = eur, rate = 0.9)),
        )

        val inUsd = ScheduledTransaction(sourceAmount = 100.0, sourceCurrency = usd)
        assertEquals(-90.0, state.signedAmount(inUsd)!!, 0.001)
        assertEquals(
            100.0,
            state.signedAmount(
                ScheduledTransaction(type = TransactionType.INCOME, sourceAmount = 100.0, sourceCurrency = eur)
            )!!,
            0.0,
        )
        // Missing rate counts 1:1 (intended behaviour)
        val inGbp = ScheduledTransaction(sourceAmount = 100.0, sourceCurrency = gbp)
        assertEquals(-100.0, state.signedAmount(inGbp)!!, 0.0)
        assertNull(state.signedAmount(ScheduledTransaction(type = TransactionType.TRANSFER, sourceAmount = 100.0)))
    }

    @Test
    fun `only visible accounts change the forecast`() {
        val usd = Currency.getInstance("USD")
        val eur = Currency.getInstance("EUR")
        val state = ScheduledState(
            settings = Settings(defaultCurrency = eur),
            fxRates = listOf(FxRate(baseCcy = usd, targetCcy = eur, rate = 0.9)),
        )
        val visible = setOf(1, 2)
        val hiddenAccountId = 3
        fun transfer(from: Int, to: Int) = ScheduledTransaction(
            accountId = from,
            targetAccountId = to,
            type = TransactionType.TRANSFER,
            sourceAmount = 100.0,
            sourceCurrency = eur,
            targetAmount = 120.0,
            targetCurrency = usd,
        )
        val incomeOfHidden =
            ScheduledTransaction(accountId = hiddenAccountId, type = TransactionType.INCOME, sourceAmount = 50.0)

        assertNull(state.visibleSignedAmount(incomeOfHidden, visible))
        assertEquals(0.0, state.visibleBalanceChange(incomeOfHidden, visible), 0.0)
        assertEquals(-100.0, state.visibleBalanceChange(transfer(1, hiddenAccountId), visible), 0.001)
        assertEquals(108.0, state.visibleBalanceChange(transfer(hiddenAccountId, 2), visible), 0.001)
        // Between visible accounts only the exchange difference is left: -100 EUR + 120 USD * 0.9
        assertEquals(8.0, state.visibleBalanceChange(transfer(1, 2), visible), 0.001)
    }
}
