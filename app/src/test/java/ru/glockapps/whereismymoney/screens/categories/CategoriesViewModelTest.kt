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
import ru.glockapps.whereismymoney.testing.assertDecimalsEqual
import java.math.BigDecimal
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

    private fun amountOf(categoryId: Int): BigDecimal =
        state.categoriesAndAmounts.entries.single { it.key.id == categoryId }.value

    // region Monthly summary (CategoryDao.selectParentCategoriesWithSummary)

    @Test
    fun `summary adds child categories, subtracts refunds and converts currencies`() = dbTest {
        insertAccount(id = 1)
        insertAccount(id = 2, currency = USD)
        insertCategory(id = 10)
        insertCategory(id = 11, parentCategoryId = 10)
        db.fxRateDao().insert(FxRate(baseCcy = USD, targetCcy = EUR, rate = BigDecimal("0.9")))
        insertTransaction(Transaction(id = 1, accountId = 1, categoryId = 10, sourceAmount = BigDecimal("30")))
        insertTransaction(Transaction(id = 2, accountId = 1, categoryId = 11, sourceAmount = BigDecimal("6")))
        insertTransaction(
            Transaction(
                id = 3,
                accountId = 1,
                categoryId = 10,
                type = TransactionType.REFUND,
                sourceAmount = BigDecimal("10"),
            ),
        )
        insertTransaction(
            Transaction(id = 4, accountId = 2, categoryId = 10, sourceAmount = BigDecimal("10"), sourceCurrency = USD),
        )
        createViewModel()

        // 30 + 6 - 10 + 10 USD * 0.9
        assertDecimalsEqual(BigDecimal("35"), amountOf(10))
        assertDecimalsEqual(BigDecimal("35"), state.totalExpenses)
    }

    @Test
    fun `summary counts equal parent and child sums both`() = dbTest {
        insertAccount(id = 1)
        insertCategory(id = 10)
        insertCategory(id = 11, parentCategoryId = 10)
        insertTransaction(Transaction(id = 1, accountId = 1, categoryId = 10, sourceAmount = BigDecimal("5")))
        insertTransaction(Transaction(id = 2, accountId = 1, categoryId = 11, sourceAmount = BigDecimal("5")))
        createViewModel()

        assertDecimalsEqual(BigDecimal("10"), amountOf(10))
    }

    @Test
    fun `summary ignores hidden accounts and other months`() = dbTest {
        insertAccount(id = 1)
        insertAccount(id = 2, hidden = true)
        insertCategory(id = 10)
        insertTransaction(Transaction(id = 1, accountId = 1, categoryId = 10, sourceAmount = BigDecimal("7")))
        insertTransaction(Transaction(id = 2, accountId = 2, categoryId = 10, sourceAmount = BigDecimal("100")))
        insertTransaction(
            Transaction(
                id = 3,
                accountId = 1,
                categoryId = 10,
                sourceAmount = BigDecimal("50"),
                creationDate = LocalDate.now().minusMonths(1),
            ),
        )
        createViewModel()

        assertDecimalsEqual(BigDecimal("7"), amountOf(10))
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
                sourceAmount = BigDecimal("50"),
                creationDate = LocalDate.now().minusMonths(1),
            ),
        )
        createViewModel()

        viewModel.onEvent(CategoriesEvent.PreviousMonth)
        advanceUntilIdle()

        assertDecimalsEqual(BigDecimal("50"), amountOf(10))
    }

    @Test
    fun `incomes and expenses are summed separately`() = dbTest {
        insertAccount(id = 1)
        insertCategory(id = 10)
        insertCategory(id = 30, type = CategoryType.INCOME)
        insertTransaction(Transaction(id = 1, accountId = 1, categoryId = 10, sourceAmount = BigDecimal("20")))
        insertTransaction(
            Transaction(
                id = 2,
                accountId = 1,
                categoryId = 30,
                type = TransactionType.INCOME,
                sourceAmount = BigDecimal("500"),
            ),
        )
        createViewModel()

        assertDecimalsEqual(BigDecimal("20"), state.totalExpenses)
        assertDecimalsEqual(BigDecimal("500"), state.totalIncome)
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
