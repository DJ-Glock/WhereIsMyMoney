package ru.glockapps.whereismymoney.screens.scheduled

import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.glockapps.whereismymoney.model.database.entities.ScheduledTransaction
import ru.glockapps.whereismymoney.model.enums.category.CategoryType
import ru.glockapps.whereismymoney.model.enums.settings.ScheduledViewMode
import ru.glockapps.whereismymoney.model.enums.transaction.HolidayStrategy
import ru.glockapps.whereismymoney.model.enums.transaction.IntervalType
import ru.glockapps.whereismymoney.model.enums.transaction.TransactionType
import ru.glockapps.whereismymoney.testing.DatabaseTest
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.util.Currency
import ru.glockapps.whereismymoney.R.string as AppText

class ScheduledViewModelTest : DatabaseTest() {

    private lateinit var viewModel: ScheduledViewModel

    private fun TestScope.createViewModel() {
        viewModel = ScheduledViewModel(db)
        keepCollecting(viewModel.state)
    }

    private suspend fun insertMonthlyExpense(
        count: Int = 0,
        date: LocalDate = MONDAY,
        intervalType: IntervalType = IntervalType.MONTH,
        interval: Int = 1,
        holidayStrategy: HolidayStrategy = HolidayStrategy.SAME_DAY,
    ): ScheduledTransaction {
        insertAccount(id = 1, balance = 100.0)
        insertCategory(id = 10)
        return insertScheduled(
            ScheduledTransaction(
                id = 1,
                accountId = 1,
                categoryId = 10,
                type = TransactionType.EXPENSE,
                sourceAmount = 40.0,
                comment = "Rent",
                plannedNextDate = date,
                realNextDate = date,
                interval = interval,
                intervalType = intervalType,
                holidayStrategy = holidayStrategy,
                count = count,
            )
        )
    }

    // region Confirming

    @Test
    fun `confirming adds the transaction, debits the account and moves the schedule`() = dbTest {
        val scheduled = insertMonthlyExpense()
        createViewModel()

        viewModel.onEvent(ScheduledEvent.AddTransaction(scheduled))
        advanceUntilIdle()

        assertEquals(60.0, balanceOf(1), 0.0)
        val transaction = transactions().single()
        assertEquals(TransactionType.EXPENSE, transaction.type)
        assertEquals(40.0, transaction.sourceAmount, 0.0)
        assertEquals(10, transaction.categoryId)
        assertEquals(MONDAY, transaction.creationDate)
        assertEquals("Rent", transaction.comment)

        val next = scheduledTransactions().single()
        assertEquals(MONDAY.plusMonths(1), next.plannedNextDate)
        assertEquals(MONDAY.plusMonths(1), next.realNextDate)
        assertEquals(AppText.scheduled_transaction_added, lastSnackbarResource())
    }

    @Test
    fun `confirming income credits the account`() = dbTest {
        insertAccount(id = 1, balance = 100.0)
        insertCategory(id = 30, type = CategoryType.INCOME)
        val salary = insertScheduled(
            ScheduledTransaction(
                id = 1,
                accountId = 1,
                categoryId = 30,
                type = TransactionType.INCOME,
                sourceAmount = 1000.0,
                plannedNextDate = MONDAY,
            )
        )
        createViewModel()

        viewModel.onEvent(ScheduledEvent.AddTransaction(salary))
        advanceUntilIdle()

        assertEquals(1100.0, balanceOf(1), 0.0)
    }

    @Test
    fun `confirming transfer to another currency credits the target amount`() = dbTest {
        insertAccount(id = 1, balance = 100.0)
        insertAccount(id = 2, balance = 0.0, currency = Currency.getInstance("USD"))
        val transfer = insertScheduled(
            ScheduledTransaction(
                id = 1,
                accountId = 1,
                targetAccountId = 2,
                type = TransactionType.TRANSFER,
                sourceAmount = 50.0,
                targetAmount = 55.0,
                targetCurrency = Currency.getInstance("USD"),
                plannedNextDate = MONDAY,
            )
        )
        createViewModel()

        viewModel.onEvent(ScheduledEvent.AddTransaction(transfer))
        advanceUntilIdle()

        assertEquals(50.0, balanceOf(1), 0.0)
        assertEquals(55.0, balanceOf(2), 0.0)
    }

    @Test
    fun `confirming the last occurrence removes the schedule`() = dbTest {
        val scheduled = insertMonthlyExpense(count = 1)
        createViewModel()

        viewModel.onEvent(ScheduledEvent.AddTransaction(scheduled))
        advanceUntilIdle()

        assertEquals(1, transactions().size)
        assertTrue(scheduledTransactions().isEmpty())
    }

    @Test
    fun `confirming decreases the remaining count`() = dbTest {
        val scheduled = insertMonthlyExpense(count = 3)
        createViewModel()

        viewModel.onEvent(ScheduledEvent.AddTransaction(scheduled))
        advanceUntilIdle()

        assertEquals(2, scheduledTransactions().single().count)
    }

    @Test
    fun `double tap on confirm adds the transaction only once`() = dbTest {
        val scheduled = insertMonthlyExpense()
        createViewModel()

        viewModel.onEvent(ScheduledEvent.AddTransaction(scheduled))
        viewModel.onEvent(ScheduledEvent.AddTransaction(scheduled))
        advanceUntilIdle()

        assertEquals(1, transactions().size)
        assertEquals(60.0, balanceOf(1), 0.0)
    }

    @Test
    fun `confirming closes the context menu`() = dbTest {
        val scheduled = insertMonthlyExpense()
        createViewModel()
        viewModel.onEvent(ScheduledEvent.OpenTransactionContextMenu(scheduled))
        advanceUntilIdle()

        viewModel.onEvent(ScheduledEvent.AddTransaction(scheduled))
        advanceUntilIdle()

        assertFalse(viewModel.state.value.showingContextMenu)
    }

    // endregion

    // region Skipping and next date

    @Test
    fun `skipping only moves the schedule`() = dbTest {
        val scheduled = insertMonthlyExpense()
        createViewModel()

        viewModel.onEvent(ScheduledEvent.SkipTransaction(scheduled))
        advanceUntilIdle()

        assertEquals(100.0, balanceOf(1), 0.0)
        assertTrue(transactions().isEmpty())
        assertEquals(MONDAY.plusMonths(1), scheduledTransactions().single().plannedNextDate)
    }

    @Test
    fun `skipping the last occurrence removes the schedule`() = dbTest {
        val scheduled = insertMonthlyExpense(count = 1)
        createViewModel()

        viewModel.onEvent(ScheduledEvent.SkipTransaction(scheduled))
        advanceUntilIdle()

        assertEquals(100.0, balanceOf(1), 0.0)
        assertTrue(transactions().isEmpty())
        assertTrue(scheduledTransactions().isEmpty())
    }

    @Test
    fun `monthly schedule returns to its day after a shorter month`() = dbTest {
        val scheduled = insertMonthlyExpense(date = LocalDate.of(2027, 1, 31))
        createViewModel()

        val dates = (1..3).map {
            viewModel.onEvent(ScheduledEvent.SkipTransaction(db.scheduledTransactionDao().selectTransactionByIdOnce(1)))
            advanceUntilIdle()
            scheduledTransactions().single().plannedNextDate
        }

        assertEquals(LocalDate.of(2027, 1, 31), scheduled.plannedNextDate)
        assertEquals(listOf(LocalDate.of(2027, 2, 28), LocalDate.of(2027, 3, 31), LocalDate.of(2027, 4, 30)), dates)
    }

    @Test
    fun `yearly schedule on February 29 returns to it in a leap year`() = dbTest {
        insertMonthlyExpense(date = LocalDate.of(2028, 2, 29), intervalType = IntervalType.YEAR)
        createViewModel()

        val dates = (1..4).map {
            viewModel.onEvent(ScheduledEvent.SkipTransaction(db.scheduledTransactionDao().selectTransactionByIdOnce(1)))
            advanceUntilIdle()
            scheduledTransactions().single().plannedNextDate
        }

        assertEquals(LocalDate.of(2029, 2, 28), dates.first())
        assertEquals(LocalDate.of(2032, 2, 29), dates.last())
    }

    @Test
    fun `next date respects interval type and count`() = dbTest {
        val scheduled = insertMonthlyExpense(intervalType = IntervalType.DAY, interval = 3)
        createViewModel()

        viewModel.onEvent(ScheduledEvent.SkipTransaction(scheduled))
        advanceUntilIdle()

        assertEquals(MONDAY.plusDays(3), scheduledTransactions().single().plannedNextDate)
    }

    @Test
    fun `next date on weekend moves to the next working day`() = dbTest {
        // Saturday + 1 week = Saturday 2025-07-19, paid on Monday 2025-07-21
        val scheduled = insertMonthlyExpense(
            date = SATURDAY,
            intervalType = IntervalType.WEEK,
            holidayStrategy = HolidayStrategy.NEXT_WORKING_DAY,
        )
        createViewModel()

        viewModel.onEvent(ScheduledEvent.SkipTransaction(scheduled))
        advanceUntilIdle()

        val next = scheduledTransactions().single()
        assertEquals(LocalDate.of(2025, 7, 19), next.plannedNextDate)
        assertEquals(LocalDate.of(2025, 7, 21), next.realNextDate)
    }

    @Test
    fun `next date on weekend moves to the previous working day`() = dbTest {
        val scheduled = insertMonthlyExpense(
            date = SATURDAY,
            intervalType = IntervalType.WEEK,
            holidayStrategy = HolidayStrategy.PREVIOUS_WORKING_DAY,
        )
        createViewModel()

        viewModel.onEvent(ScheduledEvent.SkipTransaction(scheduled))
        advanceUntilIdle()

        val next = scheduledTransactions().single()
        // Planned date is kept, so the following occurrences don't drift
        assertEquals(LocalDate.of(2025, 7, 19), next.plannedNextDate)
        assertEquals(LocalDate.of(2025, 7, 18), next.realNextDate)
    }

    // endregion

    @Test
    fun `confirmed removal deletes the schedule`() = dbTest {
        val scheduled = insertMonthlyExpense()
        createViewModel()

        viewModel.onEvent(ScheduledEvent.RemoveTransaction(scheduled))
        viewModel.onEvent(ScheduledEvent.RemoveTransactionConfirmed(scheduled))
        advanceUntilIdle()

        assertTrue(scheduledTransactions().isEmpty())
        assertEquals(100.0, balanceOf(1), 0.0)
    }

    // region Calendar

    @Test
    fun `view mode is switched and saved in settings`() = dbTest {
        createViewModel()
        assertEquals(ScheduledViewMode.LIST, viewModel.state.value.viewMode)

        viewModel.onEvent(ScheduledEvent.SwitchViewMode)
        advanceUntilIdle()
        assertEquals(ScheduledViewMode.CALENDAR, viewModel.state.value.viewMode)
        assertEquals(ScheduledViewMode.CALENDAR, db.settingsDao().selectSettingsOnce().scheduledViewMode)

        viewModel.onEvent(ScheduledEvent.SwitchViewMode)
        advanceUntilIdle()
        assertEquals(ScheduledViewMode.LIST, db.settingsDao().selectSettingsOnce().scheduledViewMode)
    }

    @Test
    fun `calendar can't go before the current month`() = dbTest {
        createViewModel()
        val currentMonth = YearMonth.now()

        viewModel.onEvent(ScheduledEvent.PreviousMonth)
        advanceUntilIdle()
        assertEquals(currentMonth, viewModel.state.value.calendarMonth)
        assertFalse(viewModel.state.value.canShowPreviousMonth)

        viewModel.onEvent(ScheduledEvent.NextMonth)
        viewModel.onEvent(ScheduledEvent.NextMonth)
        viewModel.onEvent(ScheduledEvent.PreviousMonth)
        advanceUntilIdle()
        assertEquals(currentMonth.plusMonths(1), viewModel.state.value.calendarMonth)
        assertEquals(currentMonth.plusMonths(1), viewModel.state.value.calendar.month)
        assertTrue(viewModel.state.value.canShowPreviousMonth)
    }

    @Test
    fun `forecast starts from the balance of active accounts that are not hidden`() = dbTest {
        insertAccount(id = 1, balance = 100.0)
        insertAccount(id = 2, balance = 1000.0, hidden = true)
        val archived = insertAccount(id = 3, balance = 50.0)
        db.accountDao().update(archived.copy(closeTime = LocalDateTime.now()))
        insertCategory(id = 10)
        val firstDay = YearMonth.now().atDay(1)
        insertScheduled(
            ScheduledTransaction(
                id = 1,
                accountId = 1,
                categoryId = 10,
                sourceAmount = 40.0,
                plannedNextDate = firstDay,
                realNextDate = firstDay,
                intervalType = IntervalType.MONTH,
            )
        )
        createViewModel()

        val currentMonth = viewModel.state.value.calendar
        assertEquals(40.0, currentMonth.expense, 0.0)
        assertEquals(60.0, currentMonth.forecastBalance, 0.0)
        assertEquals(mapOf(firstDay to -40.0), currentMonth.dayTotals)

        viewModel.onEvent(ScheduledEvent.NextMonth)
        advanceUntilIdle()
        assertEquals(20.0, viewModel.state.value.calendar.forecastBalance, 0.0)
    }

    @Test
    fun `calendar and forecast count only visible accounts, transfers by their visible side`() = dbTest {
        insertAccount(id = 1, balance = 100.0)
        insertAccount(id = 2, balance = 1000.0, hidden = true)
        insertCategory(id = 10, type = CategoryType.INCOME)
        val firstDay = YearMonth.now().atDay(1)
        // Income of the hidden account is not counted
        insertScheduled(
            ScheduledTransaction(
                id = 1,
                accountId = 2,
                categoryId = 10,
                type = TransactionType.INCOME,
                sourceAmount = 500.0,
                plannedNextDate = firstDay,
                realNextDate = firstDay,
                count = 1,
            )
        )
        // Transfer to the hidden account lowers the visible balance
        insertScheduled(
            ScheduledTransaction(
                id = 2,
                accountId = 1,
                targetAccountId = 2,
                type = TransactionType.TRANSFER,
                sourceAmount = 30.0,
                targetAmount = 30.0,
                plannedNextDate = firstDay,
                realNextDate = firstDay,
                count = 1,
            )
        )
        createViewModel()

        val calendar = viewModel.state.value.calendar
        assertEquals(0.0, calendar.income, 0.0)
        assertTrue(calendar.dayTotals.isEmpty())
        assertEquals(70.0, calendar.forecastBalance, 0.0)
    }

    @Test
    fun `refreshing the date keeps a later month`() = dbTest {
        createViewModel()
        viewModel.onEvent(ScheduledEvent.NextMonth)

        viewModel.onEvent(ScheduledEvent.RefreshDate)
        advanceUntilIdle()

        assertEquals(YearMonth.now().plusMonths(1), viewModel.state.value.calendarMonth)
        assertEquals(LocalDate.now(), viewModel.state.value.today)
    }

    // endregion

    private companion object {
        val MONDAY: LocalDate = LocalDate.of(2025, 7, 14)
        val SATURDAY: LocalDate = LocalDate.of(2025, 7, 12)
    }
}
