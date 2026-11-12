package ru.glockapps.whereismymoney.screens.transactions.view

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
import java.time.LocalDateTime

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
