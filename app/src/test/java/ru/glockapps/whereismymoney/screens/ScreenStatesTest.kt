package ru.glockapps.whereismymoney.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.glockapps.whereismymoney.model.database.entities.Account
import ru.glockapps.whereismymoney.model.database.entities.Category
import ru.glockapps.whereismymoney.model.database.entities.FxRate
import ru.glockapps.whereismymoney.model.database.entities.ScheduledTransaction
import ru.glockapps.whereismymoney.model.database.entities.Transaction
import ru.glockapps.whereismymoney.model.enums.category.CategoryType
import ru.glockapps.whereismymoney.model.enums.scheduled.NextDateType
import ru.glockapps.whereismymoney.model.enums.transaction.TransactionType
import ru.glockapps.whereismymoney.screens.categories.CategoriesState
import ru.glockapps.whereismymoney.screens.scheduled.ScheduledState
import ru.glockapps.whereismymoney.screens.statistics.StatisticsPeriodType
import ru.glockapps.whereismymoney.screens.statistics.StatisticsState
import ru.glockapps.whereismymoney.screens.transactions.addedit.AddEditTransactionState
import ru.glockapps.whereismymoney.screens.transactions.view.TransactionsState
import ru.glockapps.whereismymoney.testing.assertDecimalsEqual
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Currency

/** Calculations done by the screen state classes (no Android or database involved) */
class ScreenStatesTest {

    private val food = Category(id = 1, name = "Food", type = CategoryType.EXPENSE)
    private val car = Category(id = 2, name = "Car", type = CategoryType.EXPENSE)
    private val salary = Category(id = 3, name = "Salary", type = CategoryType.INCOME)

    // region StatisticsState

    private val statistics = StatisticsState(
        categoriesAndAmounts = listOf(food to BigDecimal("100"), car to BigDecimal("50"), salary to BigDecimal("1000")),
        categories = listOf(food, car, salary),
    )

    @Test
    fun `statistics show only the current type`() {
        assertEquals(listOf(food, car), statistics.shownCategoriesAndAmounts.map { it.first })
        assertDecimalsEqual(BigDecimal("150"), statistics.total)
        assertEquals(listOf(food, car), statistics.filterCategories)

        val incomes = statistics.copy(categoryType = CategoryType.INCOME)
        assertEquals(listOf(salary), incomes.shownCategoriesAndAmounts.map { it.first })
        assertDecimalsEqual(BigDecimal("1000"), incomes.total)
    }

    @Test
    fun `statistics filter excludes deselected categories of the current type only`() {
        val filtered = statistics.copy(excludedCategoryIds = setOf(car.id))

        assertTrue(filtered.filterActive)
        assertEquals(setOf(food.id), filtered.selectedFilterCategoryIds)
        assertDecimalsEqual(BigDecimal("100"), filtered.total)
        assertFalse(filtered.copy(categoryType = CategoryType.INCOME).filterActive)
    }

    @Test
    fun `statistics periods`() {
        val date = LocalDate.of(2024, 2, 10)

        assertEquals(LocalDate.of(2024, 2, 1), StatisticsState.periodStart(date, StatisticsPeriodType.MONTHLY))
        assertEquals(LocalDate.of(2024, 2, 29), StatisticsState.periodEnd(date, StatisticsPeriodType.MONTHLY))
        assertEquals(LocalDate.of(2024, 1, 1), StatisticsState.periodStart(date, StatisticsPeriodType.YEARLY))
        assertEquals(LocalDate.of(2024, 12, 31), StatisticsState.periodEnd(date, StatisticsPeriodType.YEARLY))
    }

    // endregion

    // region CategoriesState

    @Test
    fun `categories totals are split by type`() {
        val state = CategoriesState(
            categoriesAndAmounts = mapOf(
                food to BigDecimal("100"),
                car to BigDecimal("50"),
                salary to BigDecimal("1000"),
            ),
            archivedCategories = listOf(salary.copy(id = 4, archived = true)),
        )

        assertDecimalsEqual(BigDecimal("150"), state.totalExpenses)
        assertDecimalsEqual(BigDecimal("1000"), state.totalIncome)
        assertEquals(setOf(food, car), state.expenseCategoriesAndAmounts.keys)
        assertFalse(state.archivedCategoriesExist)
        assertTrue(state.copy(categoryType = CategoryType.INCOME).archivedCategoriesExist)
    }

    // endregion

    // region TransactionsState

    @Test
    fun `transactions are grouped by month, newest first`() {
        val july3 = Transaction(
            id = 1,
            creationTime = LocalDateTime.of(2025, 7, 3, 10, 0),
            creationDate = LocalDate.of(2025, 7, 3),
        )
        val july20 = Transaction(
            id = 2,
            creationTime = LocalDateTime.of(2025, 7, 20, 9, 0),
            creationDate = LocalDate.of(2025, 7, 20),
        )
        val june15 = Transaction(
            id = 3,
            creationTime = LocalDateTime.of(2025, 6, 15, 9, 0),
            creationDate = LocalDate.of(2025, 6, 15),
        )

        val grouped = TransactionsState(transactions = listOf(july3, june15, july20)).groupedTransactions

        assertEquals(listOf(LocalDate.of(2025, 7, 1), LocalDate.of(2025, 6, 1)), grouped.keys.toList())
        assertEquals(listOf(2, 1), grouped.getValue(LocalDate.of(2025, 7, 1)).map { it.id })
    }

    @Test
    fun `unknown account and category fall back to defaults`() {
        val state = TransactionsState(accounts = listOf(Account(id = 1, name = "Cash")))

        assertEquals("Cash", state.getAccount(1).name)
        assertEquals(0, state.getAccount(99).id)
        assertEquals(0, state.getCategory(99).id)
    }

    @Test
    fun `transactions filter state`() {
        val state = TransactionsState(filterCategories = listOf(food, car, salary), excludedCategoryIds = setOf(car.id))

        assertTrue(state.filterActive)
        assertEquals(setOf(food.id, salary.id), state.selectedFilterCategoryIds)
        assertFalse(state.copy(excludedCategoryIds = emptySet()).filterActive)
    }

    // endregion

    // region ScheduledState

    @Test
    fun `scheduled sum adds incomes and refunds, subtracts expenses, ignores transfers`() {
        val eur = Currency.getInstance("EUR")
        val usd = Currency.getInstance("USD")
        val state = ScheduledState(fxRates = listOf(FxRate(baseCcy = usd, targetCcy = eur, rate = BigDecimal("0.9"))))
        val transactions = listOf(
            ScheduledTransaction(type = TransactionType.INCOME, sourceAmount = BigDecimal("1000")),
            ScheduledTransaction(type = TransactionType.EXPENSE, sourceAmount = BigDecimal("200")),
            ScheduledTransaction(type = TransactionType.REFUND, sourceAmount = BigDecimal("50")),
            ScheduledTransaction(type = TransactionType.TRANSFER, sourceAmount = BigDecimal("300")),
            ScheduledTransaction(
                type = TransactionType.EXPENSE,
                sourceAmount = BigDecimal("100"),
                sourceCurrency = usd,
            ),
        )

        assertDecimalsEqual(BigDecimal("760"), state.sumUp(transactions))
    }

    @Test
    fun `scheduled transactions are grouped by next date`() {
        val today = LocalDate.now()
        val state = ScheduledState(
            transactions = listOf(
                ScheduledTransaction(id = 1, plannedNextDate = today),
                ScheduledTransaction(id = 2, plannedNextDate = today.minusDays(3)),
            ),
        )

        val grouped = state.transactionsGrouped

        assertEquals(listOf(NextDateType.PREVIOUSLY, NextDateType.TODAY), grouped.keys.toList())
        assertEquals(listOf(2), grouped.getValue(NextDateType.PREVIOUSLY).map { it.id })
    }

    // endregion

    // region AddEditTransactionState

    @Test
    fun `transaction type selects the category type`() {
        val state = AddEditTransactionState(parentCategories = listOf(food, car, salary))

        assertEquals(CategoryType.EXPENSE, state.categoryType)
        assertEquals(listOf(food, car), state.categoriesToChoose)
        assertEquals(CategoryType.EXPENSE, state.copy(transactionType = TransactionType.REFUND).categoryType)
        val income = state.copy(transactionType = TransactionType.INCOME)
        assertEquals(CategoryType.INCOME, income.categoryType)
        assertEquals(listOf(salary), income.categoriesToChoose)
    }

    @Test
    fun `editing flag is set for edited transactions only`() {
        assertFalse(AddEditTransactionState().editingTransaction)
        assertTrue(AddEditTransactionState(editedTransaction = Transaction()).editingTransaction)
        assertTrue(AddEditTransactionState(editedScheduledTransaction = ScheduledTransaction()).editingTransaction)
    }

    // endregion
}
