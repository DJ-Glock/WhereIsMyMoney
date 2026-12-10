package ru.glockapps.whereismymoney.screens.transactions.view

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.glockapps.whereismymoney.common.models.currency.PriceFormatter.DEFAULT_CURRENCY
import ru.glockapps.whereismymoney.model.database.entities.FxRate
import ru.glockapps.whereismymoney.model.database.entities.Transaction
import ru.glockapps.whereismymoney.model.enums.category.CategoryType
import ru.glockapps.whereismymoney.model.enums.transaction.TransactionType
import ru.glockapps.whereismymoney.testing.DatabaseTest
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Currency

class TransactionsViewModelTest : DatabaseTest() {

    private lateinit var viewModel: TransactionsViewModel

    private val state: TransactionsState
        get() = viewModel.state.value

    private fun TestScope.createViewModel() {
        viewModel = TransactionsViewModel(db)
        keepCollecting(viewModel.state)
    }

    private fun TestScope.removeConfirmed(transaction: Transaction, confirmations: Int = 1) {
        viewModel.onEvent(TransactionEvent.RemoveTransaction(transaction))
        repeat(confirmations) { viewModel.onEvent(TransactionEvent.RemoveTransactionConfirmed(transaction)) }
        advanceUntilIdle()
    }

    // region Removing

    @Test
    fun `removing expense returns the amount to the account`() = dbTest {
        insertAccount(id = 1, balance = 70.0)
        insertCategory(id = 10)
        val expense = insertTransaction(Transaction(id = 1, accountId = 1, categoryId = 10, sourceAmount = 30.0))
        createViewModel()

        removeConfirmed(expense)

        assertEquals(100.0, balanceOf(1), 0.0)
        assertTrue(transactions().isEmpty())
    }

    @Test
    fun `removing two transactions one right after the other reverts both`() = dbTest {
        insertAccount(id = 1, balance = 50.0)
        insertCategory(id = 10)
        val first = insertTransaction(Transaction(id = 1, accountId = 1, categoryId = 10, sourceAmount = 30.0))
        val second = insertTransaction(Transaction(id = 2, accountId = 1, categoryId = 10, sourceAmount = 20.0))
        createViewModel()

        viewModel.onEvent(TransactionEvent.RemoveTransaction(first))
        viewModel.onEvent(TransactionEvent.RemoveTransactionConfirmed(first))
        viewModel.onEvent(TransactionEvent.RemoveTransaction(second))
        viewModel.onEvent(TransactionEvent.RemoveTransactionConfirmed(second))
        advanceUntilIdle()

        assertEquals(100.0, balanceOf(1), 0.0)
        assertTrue(transactions().isEmpty())
    }

    @Test
    fun `removing income takes the amount back from the account`() = dbTest {
        insertAccount(id = 1, balance = 70.0)
        insertCategory(id = 30, type = CategoryType.INCOME)
        val income = insertTransaction(
            Transaction(id = 1, accountId = 1, categoryId = 30, type = TransactionType.INCOME, sourceAmount = 20.0)
        )
        createViewModel()

        removeConfirmed(income)

        assertEquals(50.0, balanceOf(1), 0.0)
    }

    @Test
    fun `removing transfer reverts both accounts`() = dbTest {
        insertAccount(id = 1, balance = 70.0)
        insertAccount(id = 2, balance = 50.0)
        val transfer = insertTransaction(
            Transaction(
                id = 1,
                accountId = 1,
                targetAccountId = 2,
                type = TransactionType.TRANSFER,
                sourceAmount = 30.0,
                targetAmount = 30.0,
            )
        )
        createViewModel()

        removeConfirmed(transfer)

        assertEquals(100.0, balanceOf(1), 0.0)
        assertEquals(20.0, balanceOf(2), 0.0)
    }

    @Test
    fun `double tap on remove confirmation reverts the balance only once`() = dbTest {
        insertAccount(id = 1, balance = 70.0)
        insertCategory(id = 10)
        val expense = insertTransaction(Transaction(id = 1, accountId = 1, categoryId = 10, sourceAmount = 30.0))
        createViewModel()

        removeConfirmed(expense, confirmations = 2)

        assertEquals(100.0, balanceOf(1), 0.0)
    }

    @Test
    fun `cancelled removal keeps the transaction`() = dbTest {
        insertAccount(id = 1, balance = 70.0)
        insertCategory(id = 10)
        val expense = insertTransaction(Transaction(id = 1, accountId = 1, categoryId = 10, sourceAmount = 30.0))
        createViewModel()

        viewModel.onEvent(TransactionEvent.RemoveTransaction(expense))
        viewModel.onEvent(TransactionEvent.RemoveTransactionCancelled)
        advanceUntilIdle()

        assertEquals(1, transactions().size)
        assertEquals(70.0, balanceOf(1), 0.0)
        assertFalse(state.removingTransaction)
    }

    // endregion

    // region Category filter

    private suspend fun insertFilterData() {
        insertAccount(id = 1)
        insertAccount(id = 2)
        insertCategory(id = 10, position = 2)
        insertCategory(id = 11, parentCategoryId = 10)
        insertCategory(id = 20, position = 1)
        insertCategory(id = 30, type = CategoryType.INCOME)
        insertTransaction(Transaction(id = 1, accountId = 1, categoryId = 10, sourceAmount = 1.0))
        insertTransaction(Transaction(id = 2, accountId = 1, categoryId = 11, sourceAmount = 2.0))
        insertTransaction(Transaction(id = 3, accountId = 1, categoryId = 20, sourceAmount = 3.0))
        insertTransaction(
            Transaction(id = 4, accountId = 1, categoryId = 30, type = TransactionType.INCOME, sourceAmount = 4.0)
        )
        insertTransaction(
            Transaction(
                id = 5,
                accountId = 1,
                targetAccountId = 2,
                type = TransactionType.TRANSFER,
                sourceAmount = 5.0,
            )
        )
    }

    @Test
    fun `filter offers active parent categories, expenses first, each type by position`() = dbTest {
        insertFilterData()
        createViewModel()

        assertEquals(listOf(20, 10, 30), state.filterCategories.map { it.id })
        assertFalse(state.filterActive)
        assertEquals(5, state.transactions.size)
    }

    @Test
    fun `filter keeps selected categories including their child categories`() = dbTest {
        insertFilterData()
        createViewModel()

        viewModel.onEvent(TransactionEvent.ApplyFilter(setOf(10)))
        advanceUntilIdle()

        assertTrue(state.filterActive)
        assertEquals(setOf(10), state.selectedFilterCategoryIds)
        // Transfer has no category and is hidden while the filter is active
        assertEquals(setOf(1, 2), state.transactions.map { it.id }.toSet())
    }

    @Test
    fun `selecting all categories turns the filter off`() = dbTest {
        insertFilterData()
        createViewModel()
        viewModel.onEvent(TransactionEvent.ApplyFilter(setOf(10)))
        advanceUntilIdle()

        viewModel.onEvent(TransactionEvent.ApplyFilter(setOf(10, 20, 30)))
        advanceUntilIdle()

        assertFalse(state.filterActive)
        assertEquals(5, state.transactions.size)
    }

    @Test
    fun `filter is not available when screen is opened for a category`() = dbTest {
        insertFilterData()
        createViewModel()

        viewModel.onEvent(TransactionEvent.SetCategoryId(10))
        advanceUntilIdle()

        assertFalse(state.categoryFilterAvailable)
        assertEquals(setOf(1, 2), state.transactions.map { it.id }.toSet())
    }

    @Test
    fun `account filter keeps transactions of selected accounts including transfers to them`() = dbTest {
        insertAccount(id = 1)
        insertAccount(id = 2)
        insertAccount(id = 3)
        insertCategory(id = 10)
        insertTransaction(Transaction(id = 1, accountId = 1, categoryId = 10))
        insertTransaction(Transaction(id = 2, accountId = 2, categoryId = 10))
        insertTransaction(Transaction(id = 3, accountId = 1, targetAccountId = 2, type = TransactionType.TRANSFER))
        insertTransaction(Transaction(id = 4, accountId = 1, targetAccountId = 3, type = TransactionType.TRANSFER))
        createViewModel()
        assertEquals(listOf(1, 2, 3), state.filterAccounts.map { it.id })

        viewModel.onEvent(TransactionEvent.ApplyFilter(setOf(10), selectedAccountIds = setOf(2)))
        advanceUntilIdle()

        assertTrue(state.filterActive)
        assertEquals(setOf(2), state.selectedFilterAccountIds)
        assertEquals(setOf(2, 3), state.transactions.map { it.id }.toSet())

        viewModel.onEvent(TransactionEvent.SetSearchQuery("Account"))
        advanceUntilIdle()
        assertEquals(setOf(2, 3), state.transactions.map { it.id }.toSet())
    }

    @Test
    fun `account filter shows only the selected account even when all categories are selected`() = dbTest {
        insertAccount(id = 1)
        val archived = insertAccount(id = 2)
        insertAccount(id = 3)
        db.accountDao().update(archived.copy(closeTime = LocalDateTime.now()))
        insertCategory(id = 10)
        insertCategory(id = 20)
        insertTransaction(Transaction(id = 1, accountId = 1, categoryId = 10))
        insertTransaction(Transaction(id = 2, accountId = 2, categoryId = 10))
        insertTransaction(Transaction(id = 3, accountId = 3, categoryId = 20))
        createViewModel()
        assertEquals(listOf(1, 3), state.filterAccounts.map { it.id })

        viewModel.onEvent(TransactionEvent.ApplyFilter(setOf(10, 20), selectedAccountIds = setOf(1)))
        advanceUntilIdle()

        assertEquals(listOf(1), state.transactions.map { it.id })
    }

    @Test
    fun `category screen opened from statistics keeps its account filter`() = dbTest {
        insertAccount(id = 1)
        insertAccount(id = 2)
        insertCategory(id = 10)
        insertTransaction(Transaction(id = 1, accountId = 1, categoryId = 10))
        insertTransaction(Transaction(id = 2, accountId = 2, categoryId = 10))
        createViewModel()

        viewModel.onEvent(TransactionEvent.SetCategoryId(10))
        viewModel.onEvent(TransactionEvent.SetSelectedAccounts(setOf(1)))
        advanceUntilIdle()

        assertTrue(state.filterActive)
        assertEquals(setOf(1), state.selectedFilterAccountIds)
        assertEquals(listOf(1), state.transactions.map { it.id })
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `subcategory chart follows the period and account filter and nets currency-converted refunds`() = dbTest {
        val usd = Currency.getInstance("USD")
        val gbp = Currency.getInstance("GBP")
        val day = LocalDate.of(2026, 1, 15)
        insertAccount(id = 1, currency = usd)
        insertAccount(id = 2)
        insertAccount(id = 3, hidden = true)
        val parent = insertCategory(id = 10)
        val groceries = insertCategory(id = 11, parentCategoryId = parent.id)
        val takeaway = insertCategory(id = 12, parentCategoryId = parent.id)
        val other = insertCategory(id = 13, parentCategoryId = parent.id)
        db.fxRateDao().insert(FxRate(baseCcy = usd, targetCcy = DEFAULT_CURRENCY, rate = 0.5))
        val expense = Transaction(
            accountId = 1,
            categoryId = groceries.id,
            sourceAmount = 100.0,
            sourceCurrency = usd,
            creationDate = day,
        )
        insertTransaction(expense.copy(id = 1))
        insertTransaction(expense.copy(id = 2, type = TransactionType.REFUND, sourceAmount = 20.0))
        insertTransaction(expense.copy(id = 3, categoryId = takeaway.id, sourceAmount = 30.0))
        insertTransaction(expense.copy(id = 4, categoryId = parent.id))
        insertTransaction(expense.copy(id = 5, creationDate = day.minusDays(1)))
        insertTransaction(expense.copy(id = 6, accountId = 2, sourceCurrency = DEFAULT_CURRENCY))
        insertTransaction(expense.copy(id = 7, accountId = 3, sourceCurrency = DEFAULT_CURRENCY))
        insertTransaction(expense.copy(id = 8, categoryId = other.id, sourceCurrency = gbp))

        createViewModel()
        viewModel.onEvent(TransactionEvent.SetCategoryId(parent.id))
        viewModel.onEvent(TransactionEvent.SetPeriod(day, day))
        advanceUntilIdle()

        val breakdown = viewModel.stateWithSubcategoryBreakdown(parent.id).map { it.subcategoryBreakdown }
        assertEquals(
            listOf(groceries to 140.0, takeaway to 15.0),
            breakdown.first { it != null }?.amounts,
        )

        viewModel.onEvent(TransactionEvent.SetSelectedAccounts(setOf(1)))
        advanceUntilIdle()
        assertEquals(
            SubcategoryBreakdown(parent, listOf(groceries to 40.0, takeaway to 15.0), DEFAULT_CURRENCY),
            breakdown.first { it != null },
        )
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `category with direct transactions and no subcategory amounts still has a breakdown screen`() = dbTest {
        insertAccount(id = 1)
        val parent = insertCategory(id = 10)
        val child = insertCategory(id = 11, parentCategoryId = parent.id)
        insertTransaction(Transaction(id = 1, accountId = 1, categoryId = parent.id, sourceAmount = 10.0))
        createViewModel()

        val parentState = viewModel.stateWithSubcategoryBreakdown(parent.id)
            .first { it.subcategoryBreakdown != null }
        assertEquals(parent, parentState.subcategoryBreakdown?.category)
        assertTrue(parentState.subcategoryBreakdown?.amounts?.isEmpty() == true)
        assertEquals(listOf(1), parentState.transactions.map { it.id })

        val childState = viewModel.stateWithSubcategoryBreakdown(child.id).first()
        assertNull(childState.subcategoryBreakdown)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `returning to a transaction screen keeps the period and accounts the user selected`() = dbTest {
        insertAccount(id = 1)
        insertAccount(id = 2)
        insertCategory(id = 10)
        val firstDay = LocalDate.of(2026, 1, 15)
        val secondDay = firstDay.plusDays(1)
        val expense = Transaction(accountId = 1, categoryId = 10, creationDate = firstDay)
        insertTransaction(expense.copy(id = 1))
        insertTransaction(expense.copy(id = 2, accountId = 2, creationDate = secondDay))
        createViewModel()

        viewModel.initialize(null, 10, firstDay, firstDay, setOf(1))
        advanceUntilIdle()
        assertEquals(listOf(1), state.transactions.map { it.id })

        viewModel.onEvent(TransactionEvent.SetPeriod(secondDay, secondDay))
        viewModel.onEvent(TransactionEvent.ApplyFilter(emptySet(), selectedAccountIds = setOf(2)))
        advanceUntilIdle()

        viewModel.initialize(null, 10, firstDay, firstDay, setOf(1))
        advanceUntilIdle()
        assertEquals(secondDay to secondDay, state.period)
        assertEquals(setOf(2), state.selectedFilterAccountIds)
        assertEquals(listOf(2), state.transactions.map { it.id })
    }

    @Test
    fun `account filter is not available when screen is opened for an account`() = dbTest {
        insertFilterData()
        createViewModel()

        viewModel.onEvent(TransactionEvent.SetAccountId(2))
        advanceUntilIdle()

        assertFalse(state.accountFilterAvailable)
        assertTrue(state.categoryFilterAvailable)
    }

    // endregion

    @Test
    fun `account screen shows incoming and outgoing transactions of the account`() = dbTest {
        insertFilterData()
        createViewModel()

        viewModel.onEvent(TransactionEvent.SetAccountId(2))
        advanceUntilIdle()

        assertEquals(listOf(5), state.transactions.map { it.id })
    }

    @Test
    fun `search finds transactions by comment ignoring case`() = dbTest {
        insertAccount(id = 1)
        insertCategory(id = 10)
        insertTransaction(Transaction(id = 1, accountId = 1, categoryId = 10, comment = "Coffee beans"))
        insertTransaction(Transaction(id = 2, accountId = 1, categoryId = 10, comment = "Bread"))
        createViewModel()

        viewModel.onEvent(TransactionEvent.SetSearchQuery("COFFEE"))
        advanceUntilIdle()

        assertEquals(listOf(1), state.transactions.map { it.id })
    }
}
