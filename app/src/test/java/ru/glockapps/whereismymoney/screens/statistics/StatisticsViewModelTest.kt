package ru.glockapps.whereismymoney.screens.statistics

import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.glockapps.whereismymoney.model.database.entities.Transaction
import ru.glockapps.whereismymoney.model.enums.category.CategoryType
import ru.glockapps.whereismymoney.model.enums.transaction.TransactionType
import ru.glockapps.whereismymoney.testing.DatabaseTest
import java.time.LocalDate
import java.time.LocalDateTime

class StatisticsViewModelTest : DatabaseTest() {

    private lateinit var viewModel: StatisticsViewModel

    private val state: StatisticsState
        get() = viewModel.state.value

    private fun TestScope.createViewModel() {
        viewModel = StatisticsViewModel(db)
        keepCollecting(viewModel.state)
    }

    private fun send(vararg events: StatisticsEvent) = events.forEach(viewModel::onEvent)

    private suspend fun insertData() {
        insertAccount(id = 1)
        insertCategory(id = 10)
        insertCategory(id = 20)
        insertCategory(id = 25)
        insertCategory(id = 30, type = CategoryType.INCOME)
        insertCategory(id = 40, type = CategoryType.INCOME)
        insertTransaction(Transaction(id = 1, accountId = 1, categoryId = 10, sourceAmount = 30.0))
        insertTransaction(Transaction(id = 2, accountId = 1, categoryId = 20, sourceAmount = 70.0))
        insertTransaction(
            Transaction(id = 3, accountId = 1, categoryId = 30, type = TransactionType.INCOME, sourceAmount = 1000.0)
        )
        insertTransaction(
            Transaction(id = 4, accountId = 1, categoryId = 40, type = TransactionType.INCOME, sourceAmount = 200.0)
        )
    }

    @Test
    fun `shows categories of current type with amounts, biggest first`() = dbTest {
        insertData()
        createViewModel()

        // Category 25 has no transactions and is not shown in the chart
        assertEquals(listOf(20, 10), state.shownCategoriesAndAmounts.map { it.first.id })
        assertEquals(100.0, state.total, 0.001)
    }

    @Test
    fun `archived categories with amounts are shown and can be filtered`() = dbTest {
        insertAccount(id = 1)
        val archivedParent = insertCategory(id = 10)
        insertCategory(id = 20)
        val archivedChild = insertCategory(id = 21, parentCategoryId = 20)
        val archivedEmpty = insertCategory(id = 30)
        insertTransaction(Transaction(id = 1, accountId = 1, categoryId = 10, sourceAmount = 30.0))
        insertTransaction(Transaction(id = 2, accountId = 1, categoryId = 21, sourceAmount = 70.0))
        listOf(archivedParent, archivedChild, archivedEmpty).forEach {
            db.categoryDao().update(it.copy(archived = true))
        }
        createViewModel()

        assertEquals(listOf(20, 10), state.shownCategoriesAndAmounts.map { it.first.id })
        assertEquals(100.0, state.total, 0.001)
        assertEquals(setOf(10, 20), state.filterCategories.map { it.id }.toSet())

        send(StatisticsEvent.ApplyFilter(setOf(20)))
        advanceUntilIdle()

        assertEquals(70.0, state.total, 0.001)
    }

    @Test
    fun `account filter counts only transactions of selected accounts`() = dbTest {
        insertAccount(id = 1)
        insertAccount(id = 2)
        insertAccount(id = 3, hidden = true)
        insertCategory(id = 10)
        insertCategory(id = 20)
        insertTransaction(Transaction(id = 1, accountId = 1, categoryId = 10, sourceAmount = 30.0))
        insertTransaction(Transaction(id = 2, accountId = 2, categoryId = 10, sourceAmount = 70.0))
        insertTransaction(Transaction(id = 3, accountId = 2, categoryId = 20, sourceAmount = 5.0))
        createViewModel()
        // Hidden accounts are never counted, so they are not in the filter
        assertEquals(listOf(1, 2), state.accounts.map { it.id })

        send(StatisticsEvent.ApplyFilter(setOf(10, 20), selectedAccountIds = setOf(1)))
        advanceUntilIdle()

        assertTrue(state.filterActive)
        assertEquals(setOf(1), state.selectedFilterAccountIds)
        assertEquals(listOf(10), state.shownCategoriesAndAmounts.map { it.first.id })
        assertEquals(30.0, state.total, 0.001)

        send(StatisticsEvent.SwitchCategoryType, StatisticsEvent.SwitchCategoryType)
        advanceUntilIdle()
        assertEquals(30.0, state.total, 0.001)
    }

    @Test
    fun `account filter doesn't count accounts missing in the filter`() = dbTest {
        insertAccount(id = 1)
        val archived = insertAccount(id = 2)
        db.accountDao().update(archived.copy(closeTime = LocalDateTime.now()))
        insertCategory(id = 10)
        insertTransaction(Transaction(id = 1, accountId = 1, categoryId = 10, sourceAmount = 30.0))
        insertTransaction(Transaction(id = 2, accountId = 2, categoryId = 10, sourceAmount = 70.0))
        insertAccount(id = 3)
        createViewModel()
        assertEquals(100.0, state.total, 0.001)

        send(StatisticsEvent.ApplyFilter(setOf(10), selectedAccountIds = setOf(1)))
        advanceUntilIdle()

        assertEquals(30.0, state.total, 0.001)
    }

    @Test
    fun `account filter applies to subcategories, other periods and both types`() = dbTest {
        insertAccount(id = 1)
        insertAccount(id = 2)
        insertCategory(id = 10)
        insertCategory(id = 11, parentCategoryId = 10)
        insertCategory(id = 30, type = CategoryType.INCOME)
        val lastMonth = LocalDate.now().minusMonths(1)
        insertTransaction(Transaction(id = 1, accountId = 1, categoryId = 11, sourceAmount = 10.0))
        insertTransaction(Transaction(id = 2, accountId = 2, categoryId = 11, sourceAmount = 20.0))
        insertTransaction(Transaction(id = 3, accountId = 2, categoryId = 10, sourceAmount = 40.0))
        insertTransaction(
            Transaction(id = 4, accountId = 2, categoryId = 10, sourceAmount = 80.0, creationDate = lastMonth)
        )
        insertTransaction(
            Transaction(id = 5, accountId = 2, categoryId = 30, type = TransactionType.INCOME, sourceAmount = 500.0)
        )
        createViewModel()
        assertEquals(70.0, state.total, 0.001)

        send(StatisticsEvent.ApplyFilter(setOf(10), selectedAccountIds = setOf(1)))
        advanceUntilIdle()
        assertEquals(10.0, state.total, 0.001)

        send(StatisticsEvent.PreviousPeriod)
        advanceUntilIdle()
        assertEquals(0.0, state.total, 0.001)

        send(StatisticsEvent.NextPeriod, StatisticsEvent.SwitchCategoryType)
        advanceUntilIdle()
        assertEquals(0.0, state.total, 0.001)
    }

    @Test
    fun `switching type shows incomes`() = dbTest {
        insertData()
        createViewModel()

        send(StatisticsEvent.SwitchCategoryType)
        advanceUntilIdle()

        assertEquals(listOf(30, 40), state.shownCategoriesAndAmounts.map { it.first.id })
        assertEquals(1200.0, state.total, 0.001)
    }

    @Test
    fun `filter hides deselected categories and keeps the other type untouched`() = dbTest {
        insertData()
        createViewModel()

        send(StatisticsEvent.ApplyFilter(setOf(10, 25)))
        advanceUntilIdle()
        assertTrue(state.filterActive)
        assertEquals(30.0, state.total, 0.001)

        send(StatisticsEvent.SwitchCategoryType)
        advanceUntilIdle()
        assertFalse(state.filterActive)
        send(StatisticsEvent.ApplyFilter(setOf(30)))
        advanceUntilIdle()
        assertEquals(1000.0, state.total, 0.001)

        send(StatisticsEvent.SwitchCategoryType)
        advanceUntilIdle()
        // Expense filter applied before is still there
        assertEquals(setOf(10, 25), state.selectedFilterCategoryIds)
        assertEquals(30.0, state.total, 0.001)
    }

    @Test
    fun `previous period in monthly mode shows the previous month`() = dbTest {
        insertAccount(id = 1)
        insertCategory(id = 10)
        insertTransaction(
            Transaction(
                id = 1,
                accountId = 1,
                categoryId = 10,
                sourceAmount = 40.0,
                creationDate = LocalDate.now().minusMonths(1),
            )
        )
        createViewModel()
        assertEquals(0.0, state.total, 0.001)

        send(StatisticsEvent.PreviousPeriod)
        advanceUntilIdle()

        assertEquals(40.0, state.total, 0.001)
    }

    @Test
    fun `yearly mode sums up the whole year`() = dbTest {
        insertAccount(id = 1)
        insertCategory(id = 10)
        val today = LocalDate.now()
        insertTransaction(
            Transaction(id = 1, accountId = 1, categoryId = 10, sourceAmount = 40.0, creationDate = today.withDayOfYear(1))
        )
        insertTransaction(
            Transaction(id = 2, accountId = 1, categoryId = 10, sourceAmount = 60.0, creationDate = today)
        )
        createViewModel()

        send(StatisticsEvent.SetPeriodType(StatisticsPeriodType.YEARLY))
        advanceUntilIdle()

        assertEquals(today.withDayOfYear(1), state.periodStart)
        assertEquals(100.0, state.total, 0.001)
    }

    @Test
    fun `navigation in yearly mode moves by a year`() = dbTest {
        createViewModel()
        val month = state.selectedMonth

        send(StatisticsEvent.SetPeriodType(StatisticsPeriodType.YEARLY), StatisticsEvent.NextPeriod)
        advanceUntilIdle()

        assertEquals(month.plusYears(1), state.selectedMonth)
    }
}
