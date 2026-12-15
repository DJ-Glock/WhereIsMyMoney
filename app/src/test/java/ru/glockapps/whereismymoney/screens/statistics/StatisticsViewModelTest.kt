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
import ru.glockapps.whereismymoney.testing.assertDecimalsEqual
import java.math.BigDecimal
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
        insertTransaction(Transaction(id = 1, accountId = 1, categoryId = 10, sourceAmount = BigDecimal("30")))
        insertTransaction(Transaction(id = 2, accountId = 1, categoryId = 20, sourceAmount = BigDecimal("70")))
        insertTransaction(
            Transaction(
                id = 3,
                accountId = 1,
                categoryId = 30,
                type = TransactionType.INCOME,
                sourceAmount = BigDecimal("1000"),
            ),
        )
        insertTransaction(
            Transaction(
                id = 4,
                accountId = 1,
                categoryId = 40,
                type = TransactionType.INCOME,
                sourceAmount = BigDecimal("200"),
            ),
        )
    }

    @Test
    fun `shows categories of current type with amounts, biggest first`() = dbTest {
        insertData()
        createViewModel()

        // Category 25 has no transactions and is not shown in the chart
        assertEquals(listOf(20, 10), state.shownCategoriesAndAmounts.map { it.first.id })
        assertDecimalsEqual(BigDecimal("100"), state.total)
    }

    @Test
    fun `archived categories with amounts are shown and can be filtered`() = dbTest {
        insertAccount(id = 1)
        val archivedParent = insertCategory(id = 10)
        insertCategory(id = 20)
        val archivedChild = insertCategory(id = 21, parentCategoryId = 20)
        val archivedEmpty = insertCategory(id = 30)
        insertTransaction(Transaction(id = 1, accountId = 1, categoryId = 10, sourceAmount = BigDecimal("30")))
        insertTransaction(Transaction(id = 2, accountId = 1, categoryId = 21, sourceAmount = BigDecimal("70")))
        listOf(archivedParent, archivedChild, archivedEmpty).forEach {
            db.categoryDao().update(it.copy(archived = true))
        }
        createViewModel()

        assertEquals(listOf(20, 10), state.shownCategoriesAndAmounts.map { it.first.id })
        assertDecimalsEqual(BigDecimal("100"), state.total)
        assertEquals(setOf(10, 20), state.filterCategories.map { it.id }.toSet())

        send(StatisticsEvent.ApplyFilter(setOf(20)))
        advanceUntilIdle()

        assertDecimalsEqual(BigDecimal("70"), state.total)
    }

    @Test
    fun `account filter counts only transactions of selected accounts`() = dbTest {
        insertAccount(id = 1)
        insertAccount(id = 2)
        insertAccount(id = 3, hidden = true)
        insertCategory(id = 10)
        insertCategory(id = 20)
        insertTransaction(Transaction(id = 1, accountId = 1, categoryId = 10, sourceAmount = BigDecimal("30")))
        insertTransaction(Transaction(id = 2, accountId = 2, categoryId = 10, sourceAmount = BigDecimal("70")))
        insertTransaction(Transaction(id = 3, accountId = 2, categoryId = 20, sourceAmount = BigDecimal("5")))
        createViewModel()
        // Hidden accounts are never counted, so they are not in the filter
        assertEquals(listOf(1, 2), state.accounts.map { it.id })

        send(StatisticsEvent.ApplyFilter(setOf(10, 20), selectedAccountIds = setOf(1)))
        advanceUntilIdle()

        assertTrue(state.filterActive)
        assertEquals(setOf(1), state.selectedFilterAccountIds)
        assertEquals(listOf(10), state.shownCategoriesAndAmounts.map { it.first.id })
        assertDecimalsEqual(BigDecimal("30"), state.total)

        send(StatisticsEvent.SwitchCategoryType, StatisticsEvent.SwitchCategoryType)
        advanceUntilIdle()
        assertDecimalsEqual(BigDecimal("30"), state.total)
    }

    @Test
    fun `account filter doesn't count accounts missing in the filter`() = dbTest {
        insertAccount(id = 1)
        val archived = insertAccount(id = 2)
        db.accountDao().update(archived.copy(closeTime = LocalDateTime.now()))
        insertCategory(id = 10)
        insertTransaction(Transaction(id = 1, accountId = 1, categoryId = 10, sourceAmount = BigDecimal("30")))
        insertTransaction(Transaction(id = 2, accountId = 2, categoryId = 10, sourceAmount = BigDecimal("70")))
        insertAccount(id = 3)
        createViewModel()
        assertDecimalsEqual(BigDecimal("100"), state.total)

        send(StatisticsEvent.ApplyFilter(setOf(10), selectedAccountIds = setOf(1)))
        advanceUntilIdle()

        assertDecimalsEqual(BigDecimal("30"), state.total)
    }

    @Test
    fun `account filter applies to subcategories, other periods and both types`() = dbTest {
        insertAccount(id = 1)
        insertAccount(id = 2)
        insertCategory(id = 10)
        insertCategory(id = 11, parentCategoryId = 10)
        insertCategory(id = 30, type = CategoryType.INCOME)
        val lastMonth = LocalDate.now().minusMonths(1)
        insertTransaction(Transaction(id = 1, accountId = 1, categoryId = 11, sourceAmount = BigDecimal("10")))
        insertTransaction(Transaction(id = 2, accountId = 2, categoryId = 11, sourceAmount = BigDecimal("20")))
        insertTransaction(Transaction(id = 3, accountId = 2, categoryId = 10, sourceAmount = BigDecimal("40")))
        insertTransaction(
            Transaction(
                id = 4,
                accountId = 2,
                categoryId = 10,
                sourceAmount = BigDecimal("80"),
                creationDate = lastMonth,
            ),
        )
        insertTransaction(
            Transaction(
                id = 5,
                accountId = 2,
                categoryId = 30,
                type = TransactionType.INCOME,
                sourceAmount = BigDecimal("500"),
            ),
        )
        createViewModel()
        assertDecimalsEqual(BigDecimal("70"), state.total)

        send(StatisticsEvent.ApplyFilter(setOf(10), selectedAccountIds = setOf(1)))
        advanceUntilIdle()
        assertDecimalsEqual(BigDecimal("10"), state.total)

        send(StatisticsEvent.PreviousPeriod)
        advanceUntilIdle()
        assertDecimalsEqual(BigDecimal.ZERO, state.total)

        send(StatisticsEvent.NextPeriod, StatisticsEvent.SwitchCategoryType)
        advanceUntilIdle()
        assertDecimalsEqual(BigDecimal.ZERO, state.total)
    }

    @Test
    fun `switching type shows incomes`() = dbTest {
        insertData()
        createViewModel()

        send(StatisticsEvent.SwitchCategoryType)
        advanceUntilIdle()

        assertEquals(listOf(30, 40), state.shownCategoriesAndAmounts.map { it.first.id })
        assertDecimalsEqual(BigDecimal("1200"), state.total)
    }

    @Test
    fun `filter hides deselected categories and keeps the other type untouched`() = dbTest {
        insertData()
        createViewModel()

        send(StatisticsEvent.ApplyFilter(setOf(10, 25)))
        advanceUntilIdle()
        assertTrue(state.filterActive)
        assertDecimalsEqual(BigDecimal("30"), state.total)

        send(StatisticsEvent.SwitchCategoryType)
        advanceUntilIdle()
        assertFalse(state.filterActive)
        send(StatisticsEvent.ApplyFilter(setOf(30)))
        advanceUntilIdle()
        assertDecimalsEqual(BigDecimal("1000"), state.total)

        send(StatisticsEvent.SwitchCategoryType)
        advanceUntilIdle()
        // Expense filter applied before is still there
        assertEquals(setOf(10, 25), state.selectedFilterCategoryIds)
        assertDecimalsEqual(BigDecimal("30"), state.total)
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
                sourceAmount = BigDecimal("40"),
                creationDate = LocalDate.now().minusMonths(1),
            ),
        )
        createViewModel()
        assertDecimalsEqual(BigDecimal.ZERO, state.total)

        send(StatisticsEvent.PreviousPeriod)
        advanceUntilIdle()

        assertDecimalsEqual(BigDecimal("40"), state.total)
    }

    @Test
    fun `yearly mode sums up the whole year`() = dbTest {
        insertAccount(id = 1)
        insertCategory(id = 10)
        val today = LocalDate.now()
        insertTransaction(
            Transaction(
                id = 1,
                accountId = 1,
                categoryId = 10,
                sourceAmount = BigDecimal("40"),
                creationDate = today.withDayOfYear(1),
            ),
        )
        insertTransaction(
            Transaction(id = 2, accountId = 1, categoryId = 10, sourceAmount = BigDecimal("60"), creationDate = today),
        )
        createViewModel()

        send(StatisticsEvent.SetPeriodType(StatisticsPeriodType.YEARLY))
        advanceUntilIdle()

        assertEquals(today.withDayOfYear(1), state.periodStart)
        assertDecimalsEqual(BigDecimal("100"), state.total)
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
