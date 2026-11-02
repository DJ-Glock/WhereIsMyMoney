package ru.glockapps.whereismymoney.screens.categories

import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import org.junit.Assert.assertEquals
import org.junit.Test
import ru.glockapps.whereismymoney.model.database.entities.FxRate
import ru.glockapps.whereismymoney.model.database.entities.Transaction
import ru.glockapps.whereismymoney.model.enums.category.CategoryType
import ru.glockapps.whereismymoney.model.enums.transaction.TransactionType
import ru.glockapps.whereismymoney.testing.DatabaseTest
import java.time.LocalDate
import java.util.Currency

class CategoriesViewModelTest : DatabaseTest() {

    private lateinit var viewModel: CategoriesViewModel

    private val state: CategoriesState
        get() = viewModel.state.value

    private fun TestScope.createViewModel() {
        viewModel = CategoriesViewModel(db)
        keepCollecting(viewModel.state)
    }

    private fun amountOf(categoryId: Int): Double =
        state.categoriesAndAmounts.entries.single { it.key.id == categoryId }.value

    // region Monthly summary (CategoryDao.selectActiveParentCategoriesWithSummary)

    @Test
    fun `summary adds child categories, subtracts refunds and converts currencies`() = dbTest {
        insertAccount(id = 1)
        insertAccount(id = 2, currency = USD)
        insertCategory(id = 10)
        insertCategory(id = 11, parentCategoryId = 10)
        db.fxRateDao().insert(FxRate(baseCcy = USD, targetCcy = EUR, rate = 0.9))
        insertTransaction(Transaction(id = 1, accountId = 1, categoryId = 10, sourceAmount = 30.0))
        insertTransaction(Transaction(id = 2, accountId = 1, categoryId = 11, sourceAmount = 6.0))
        insertTransaction(
            Transaction(id = 3, accountId = 1, categoryId = 10, type = TransactionType.REFUND, sourceAmount = 10.0)
        )
        insertTransaction(
            Transaction(id = 4, accountId = 2, categoryId = 10, sourceAmount = 10.0, sourceCurrency = USD)
        )
        createViewModel()

        // 30 + 6 - 10 + 10 USD * 0.9
        assertEquals(35.0, amountOf(10), 0.001)
        assertEquals(35.0, state.totalExpenses, 0.001)
    }

    @Test
    fun `summary counts equal parent and child sums both`() = dbTest {
        insertAccount(id = 1)
        insertCategory(id = 10)
        insertCategory(id = 11, parentCategoryId = 10)
        insertTransaction(Transaction(id = 1, accountId = 1, categoryId = 10, sourceAmount = 5.0))
        insertTransaction(Transaction(id = 2, accountId = 1, categoryId = 11, sourceAmount = 5.0))
        createViewModel()

        assertEquals(10.0, amountOf(10), 0.001)
    }

    @Test
    fun `summary ignores hidden accounts and other months`() = dbTest {
        insertAccount(id = 1)
        insertAccount(id = 2, hidden = true)
        insertCategory(id = 10)
        insertTransaction(Transaction(id = 1, accountId = 1, categoryId = 10, sourceAmount = 7.0))
        insertTransaction(Transaction(id = 2, accountId = 2, categoryId = 10, sourceAmount = 100.0))
        insertTransaction(
            Transaction(
                id = 3,
                accountId = 1,
                categoryId = 10,
                sourceAmount = 50.0,
                creationDate = LocalDate.now().minusMonths(1),
            )
        )
        createViewModel()

        assertEquals(7.0, amountOf(10), 0.001)
    }

    @Test
    fun `previous month shows transactions of that month`() = dbTest {
        insertAccount(id = 1)
        insertCategory(id = 10)
        insertTransaction(
            Transaction(
                id = 1,
                accountId = 1,
                categoryId = 10,
                sourceAmount = 50.0,
                creationDate = LocalDate.now().minusMonths(1),
            )
        )
        createViewModel()

        viewModel.onEvent(CategoriesEvent.PreviousMonth)
        advanceUntilIdle()

        assertEquals(50.0, amountOf(10), 0.001)
    }

    @Test
    fun `incomes and expenses are summed separately`() = dbTest {
        insertAccount(id = 1)
        insertCategory(id = 10)
        insertCategory(id = 30, type = CategoryType.INCOME)
        insertTransaction(Transaction(id = 1, accountId = 1, categoryId = 10, sourceAmount = 20.0))
        insertTransaction(
            Transaction(id = 2, accountId = 1, categoryId = 30, type = TransactionType.INCOME, sourceAmount = 500.0)
        )
        createViewModel()

        assertEquals(20.0, state.totalExpenses, 0.001)
        assertEquals(500.0, state.totalIncome, 0.001)
    }

    // endregion

    @Test
    fun `reordering saves positions starting from one`() = dbTest {
        val first = insertCategory(id = 1, position = 1)
        val second = insertCategory(id = 2, position = 2)
        val third = insertCategory(id = 3, position = 3)
        createViewModel()

        viewModel.onEvent(CategoriesEvent.ReorderCategories(listOf(third, first, second)))
        advanceUntilIdle()

        assertEquals(1, db.categoryDao().selectCategoryByIdOnce(3).position)
        assertEquals(2, db.categoryDao().selectCategoryByIdOnce(1).position)
        assertEquals(3, db.categoryDao().selectCategoryByIdOnce(2).position)
    }

    @Test
    fun `switching type and editing mode toggles them`() = dbTest {
        createViewModel()

        viewModel.onEvent(CategoriesEvent.SwitchCategoryType)
        viewModel.onEvent(CategoriesEvent.EnableDisableEditingMode)
        advanceUntilIdle()

        assertEquals(CategoryType.INCOME, state.categoryType)
        assertEquals(true, state.editingMode)
    }

    private companion object {
        val EUR: Currency = Currency.getInstance("EUR")
        val USD: Currency = Currency.getInstance("USD")
    }
}
