package ru.glockapps.whereismymoney.screens.transactions.addedit

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.glockapps.whereismymoney.common.ext.getNextWorkingDate
import ru.glockapps.whereismymoney.common.models.currency.PriceFormatter.DECIMAL_SEPARATOR
import ru.glockapps.whereismymoney.model.database.entities.Transaction
import ru.glockapps.whereismymoney.model.enums.category.CategoryType
import ru.glockapps.whereismymoney.model.enums.transaction.HolidayStrategy
import ru.glockapps.whereismymoney.model.enums.transaction.TransactionType
import ru.glockapps.whereismymoney.screens.transactions.addedit.AddEditTransactionEvent.PressBackspaceButton
import ru.glockapps.whereismymoney.screens.transactions.addedit.AddEditTransactionEvent.PressDivideButton
import ru.glockapps.whereismymoney.screens.transactions.addedit.AddEditTransactionEvent.PressEqualsButton
import ru.glockapps.whereismymoney.screens.transactions.addedit.AddEditTransactionEvent.PressMinusButton
import ru.glockapps.whereismymoney.screens.transactions.addedit.AddEditTransactionEvent.PressMultiplyButton
import ru.glockapps.whereismymoney.screens.transactions.addedit.AddEditTransactionEvent.PressNegativeButton
import ru.glockapps.whereismymoney.screens.transactions.addedit.AddEditTransactionEvent.PressNumericButton
import ru.glockapps.whereismymoney.screens.transactions.addedit.AddEditTransactionEvent.PressPlusButton
import ru.glockapps.whereismymoney.screens.transactions.addedit.AddEditTransactionEvent.ResetCalculator
import ru.glockapps.whereismymoney.screens.transactions.addedit.AddEditTransactionEvent.SelectTargetAmount
import ru.glockapps.whereismymoney.screens.transactions.addedit.AddEditTransactionEvent.SetEditTransactionType
import ru.glockapps.whereismymoney.screens.transactions.addedit.AddEditTransactionEvent.SetParentCategoryId
import ru.glockapps.whereismymoney.screens.transactions.addedit.AddEditTransactionEvent.SetSourceAccountId
import ru.glockapps.whereismymoney.screens.transactions.addedit.AddEditTransactionEvent.SetTargetAccountId
import ru.glockapps.whereismymoney.testing.DatabaseTest
import ru.glockapps.whereismymoney.testing.assertDecimalsEqual
import java.math.BigDecimal
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import java.util.Currency
import java.util.Locale
import ru.glockapps.whereismymoney.R.string as AppText

@OptIn(ExperimentalCoroutinesApi::class)
class AddEditTransactionViewModelTest : DatabaseTest() {

    private lateinit var viewModel: AddEditTransactionViewModel
    private var navigateUpCalls = 0

    private val state: AddEditTransactionState
        get() = viewModel.state.value

    private fun TestScope.createViewModel() {
        viewModel = AddEditTransactionViewModel(db)
        keepCollecting(viewModel.state)
    }

    private fun send(vararg events: AddEditTransactionEvent) = events.forEach(viewModel::onEvent)

    /** Taps the keypad without waiting between taps, like a fast user on a slow device */
    private fun press(keys: String) = keys.forEach { key ->
        viewModel.onEvent(
            when (key) {
                '.' -> PressNumericButton(DECIMAL_SEPARATOR)
                '+' -> PressPlusButton
                '-' -> PressMinusButton
                '*' -> PressMultiplyButton
                '/' -> PressDivideButton
                '=' -> PressEqualsButton
                '<' -> PressBackspaceButton
                else -> PressNumericButton(key.toString())
            },
        )
    }

    private fun save() = viewModel.onEvent(
        AddEditTransactionEvent.SaveTransaction {
            navigateUpCalls++
            true
        },
    )

    // region Calculator

    @Test
    fun `fast key presses are not lost`() = dbTest {
        createViewModel()
        press("250")
        advanceUntilIdle()
        assertEquals("250", state.amount)
    }

    @Test
    fun `leading zero is replaced by the next digit`() = dbTest {
        createViewModel()
        press("07")
        advanceUntilIdle()
        assertEquals("7", state.amount)
    }

    @Test
    fun `keypad caps whole digits but still accepts cents`() = dbTest {
        createViewModel()
        val limit = "9".repeat(20)
        press(limit + "1.25")
        advanceUntilIdle()
        assertEquals("$limit${DECIMAL_SEPARATOR}25", state.amount)
    }

    @Test
    fun `overflow keeps operands and cannot be saved as a zero transaction`() = dbTest {
        insertAccount(id = 1)
        insertCategory(id = 10)
        createViewModel()
        send(SetSourceAccountId(1), SetParentCategoryId(10))
        val limit = "9".repeat(20)
        press("$limit*2=")
        advanceUntilIdle()
        assertEquals(limit, state.calcOperand)
        assertEquals("2", state.amount)
        save()
        advanceUntilIdle()
        assertEquals(AppText.enter_correct_amount, lastSnackbarResource())
        assertTrue(transactions().isEmpty())
        assertEquals(0, navigateUpCalls)

        press("<1=")
        advanceUntilIdle()
        assertEquals(limit, state.amount)
        assertEquals("", state.calcOperand)
    }

    @Test
    fun `only two decimal digits are accepted`() = dbTest {
        createViewModel()
        press("1.234")
        advanceUntilIdle()
        assertEquals("1${DECIMAL_SEPARATOR}23", state.amount)
    }

    @Test
    fun `second decimal separator is ignored`() = dbTest {
        createViewModel()
        press("1..5")
        advanceUntilIdle()
        assertEquals("1${DECIMAL_SEPARATOR}5", state.amount)
    }

    @Test
    fun `backspace removes the last character`() = dbTest {
        createViewModel()
        press("123<")
        advanceUntilIdle()
        assertEquals("12", state.amount)
    }

    @Test
    fun `negative button toggles the sign`() = dbTest {
        createViewModel()
        press("5")
        send(PressNegativeButton)
        advanceUntilIdle()
        assertEquals("-5", state.amount)

        send(PressNegativeButton)
        advanceUntilIdle()
        assertEquals("5", state.amount)
    }

    @Test
    fun `adds`() = dbTest {
        createViewModel()
        press("12+3=")
        advanceUntilIdle()
        assertEquals("15.0", state.amount)
    }

    @Test
    fun `subtracts`() = dbTest {
        createViewModel()
        press("10-4=")
        advanceUntilIdle()
        assertEquals("6.0", state.amount)
    }

    @Test
    fun `multiplies decimal numbers`() = dbTest {
        createViewModel()
        press("2.5*4=")
        advanceUntilIdle()
        assertEquals("10.0", state.amount)
    }

    @Test
    fun `divides and rounds the result to two decimals`() = dbTest {
        createViewModel()
        press("10/3=")
        advanceUntilIdle()
        assertEquals("3.33", state.amount)
    }

    @Test
    fun `division by zero is ignored`() = dbTest {
        createViewModel()
        press("7/0=")
        advanceUntilIdle()
        assertEquals("0", state.amount)
        assertEquals("7", state.calcOperand)
    }

    @Test
    fun `pressing the same operation twice cancels it`() = dbTest {
        createViewModel()
        press("5++")
        advanceUntilIdle()
        assertEquals("5", state.amount)
        assertEquals("", state.calcOperand)
        assertEquals("", state.calcOperation)
    }

    @Test
    fun `next operation calculates the pending one`() = dbTest {
        createViewModel()
        press("2+3+")
        advanceUntilIdle()
        assertEquals("5.0", state.amount)
    }

    @Test
    fun `reset clears amount and pending operation`() = dbTest {
        createViewModel()
        press("5+")
        send(ResetCalculator)
        advanceUntilIdle()
        assertEquals("", state.amount)
        assertEquals("", state.calcOperand)
        assertEquals("", state.calcOperation)
    }

    @Test
    fun `target amount is entered separately from amount`() = dbTest {
        createViewModel()
        press("10")
        send(SelectTargetAmount)
        press("12")
        advanceUntilIdle()
        assertEquals("10", state.amount)
        assertEquals("12", state.targetAmount)
    }

    // endregion

    // region Validation

    @Test
    fun `saving without account shows error and saves nothing`() = dbTest {
        insertCategory(id = 10)
        createViewModel()
        send(SetParentCategoryId(10))
        press("5")
        advanceUntilIdle()

        save()
        advanceUntilIdle()

        assertEquals(AppText.select_correct_account, lastSnackbarResource())
        assertTrue(transactions().isEmpty())
        assertEquals(0, navigateUpCalls)
    }

    @Test
    fun `saving without amount shows error`() = dbTest {
        insertAccount(id = 1)
        insertCategory(id = 10)
        createViewModel()
        send(SetSourceAccountId(1), SetParentCategoryId(10))
        advanceUntilIdle()

        save()
        advanceUntilIdle()

        assertEquals(AppText.enter_correct_amount, lastSnackbarResource())
        assertTrue(transactions().isEmpty())
    }

    @Test
    fun `saving expense without category shows error`() = dbTest {
        insertAccount(id = 1)
        createViewModel()
        send(SetSourceAccountId(1))
        press("5")
        advanceUntilIdle()

        save()
        advanceUntilIdle()

        assertEquals(AppText.select_correct_category, lastSnackbarResource())
        assertTrue(transactions().isEmpty())
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `new expense with active subcategory requires a selection before saving`() = dbTest {
        insertAccount(id = 1, balance = BigDecimal("100"))
        insertCategory(id = 10)
        val child = insertCategory(id = 11, parentCategoryId = 10)
        createViewModel()
        send(SetSourceAccountId(1), SetParentCategoryId(10))
        press("25")
        advanceUntilIdle()

        save()
        advanceUntilIdle()

        assertTrue(state.showingSubcategoryRequiredDialog)
        assertTrue(transactions().isEmpty())
        assertDecimalsEqual(BigDecimal("100"), balanceOf(1))
        assertEquals(0, navigateUpCalls)

        send(AddEditTransactionEvent.DismissSubcategoryRequiredDialog)
        advanceUntilIdle()
        assertFalse(state.showingSubcategoryRequiredDialog)

        send(AddEditTransactionEvent.SetChildCategory(child))
        save()
        advanceUntilIdle()

        assertEquals(child.id, transactions().single().categoryId)
        assertDecimalsEqual(BigDecimal("75"), balanceOf(1))
        assertEquals(1, navigateUpCalls)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `new scheduled income with active subcategory requires a selection before saving`() = dbTest {
        insertAccount(id = 1)
        insertCategory(id = 10, type = CategoryType.INCOME)
        insertCategory(id = 11, type = CategoryType.INCOME, parentCategoryId = 10)
        createViewModel()
        send(
            SetEditTransactionType(TransactionType.INCOME),
            AddEditTransactionEvent.SwitchSchedulingTransaction,
            SetSourceAccountId(1),
            SetParentCategoryId(10),
        )
        press("25")
        advanceUntilIdle()

        save()
        advanceUntilIdle()

        assertTrue(state.showingSubcategoryRequiredDialog)
        assertTrue(scheduledTransactions().isEmpty())
        assertEquals(0, navigateUpCalls)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `archived subcategories do not prevent saving to their parent`() = dbTest {
        insertAccount(id = 1, balance = BigDecimal("100"))
        insertCategory(id = 10)
        val child = insertCategory(id = 11, parentCategoryId = 10)
        db.categoryDao().update(child.copy(archived = true))
        createViewModel()
        send(SetSourceAccountId(1), SetParentCategoryId(10))
        press("25")
        advanceUntilIdle()

        save()
        advanceUntilIdle()

        assertFalse(state.showingSubcategoryRequiredDialog)
        assertEquals(10, transactions().single().categoryId)
    }

    @Test
    fun `saving transfer without target account shows error`() = dbTest {
        insertAccount(id = 1)
        createViewModel()
        send(SetEditTransactionType(TransactionType.TRANSFER), SetSourceAccountId(1))
        press("5")
        advanceUntilIdle()

        save()
        advanceUntilIdle()

        assertEquals(AppText.select_correct_target_account, lastSnackbarResource())
        assertTrue(transactions().isEmpty())
    }

    @Test
    fun `transaction can be saved after fixing a validation error`() = dbTest {
        insertAccount(id = 1, balance = BigDecimal("100"))
        insertCategory(id = 10)
        createViewModel()
        send(SetSourceAccountId(1), SetParentCategoryId(10))
        advanceUntilIdle()
        save()
        advanceUntilIdle()

        press("5")
        advanceUntilIdle()
        save()
        advanceUntilIdle()

        assertEquals(1, transactions().size)
        assertDecimalsEqual(BigDecimal("95"), balanceOf(1))
    }

    // endregion

    // region Saving

    @Test
    fun `new expense debits the account and closes the screen`() = dbTest {
        insertAccount(id = 1, balance = BigDecimal("100"))
        insertCategory(id = 10)
        createViewModel()
        send(SetSourceAccountId(1), SetParentCategoryId(10))
        press("25")
        advanceUntilIdle()

        save()
        advanceUntilIdle()

        assertDecimalsEqual(BigDecimal("75"), balanceOf(1))
        val transaction = transactions().single()
        assertEquals(TransactionType.EXPENSE, transaction.type)
        assertDecimalsEqual(BigDecimal("25"), transaction.sourceAmount)
        assertEquals(10, transaction.categoryId)
        assertEquals(1, navigateUpCalls)
    }

    @Test
    fun `new income credits the account`() = dbTest {
        insertAccount(id = 1, balance = BigDecimal("100"))
        insertCategory(id = 30, type = CategoryType.INCOME)
        createViewModel()
        send(SetEditTransactionType(TransactionType.INCOME), SetSourceAccountId(1), SetParentCategoryId(30))
        press("25")
        advanceUntilIdle()

        save()
        advanceUntilIdle()

        assertDecimalsEqual(BigDecimal("125"), balanceOf(1))
        assertEquals(TransactionType.INCOME, transactions().single().type)
    }

    @Test
    fun `new refund credits the account`() = dbTest {
        insertAccount(id = 1, balance = BigDecimal("100"))
        insertCategory(id = 10)
        createViewModel()
        send(SetEditTransactionType(TransactionType.REFUND), SetSourceAccountId(1), SetParentCategoryId(10))
        press("15")
        advanceUntilIdle()

        save()
        advanceUntilIdle()

        assertDecimalsEqual(BigDecimal("115"), balanceOf(1))
        val transaction = transactions().single()
        assertEquals(TransactionType.REFUND, transaction.type)
        assertEquals(10, transaction.categoryId)
    }

    @Test
    fun `transfer in the same currency moves the amount between accounts`() = dbTest {
        insertAccount(id = 1, balance = BigDecimal("100"))
        insertAccount(id = 2, balance = BigDecimal("20"))
        createViewModel()
        send(SetEditTransactionType(TransactionType.TRANSFER), SetSourceAccountId(1), SetTargetAccountId(2))
        press("30")
        advanceUntilIdle()

        save()
        advanceUntilIdle()

        assertDecimalsEqual(BigDecimal("70"), balanceOf(1))
        assertDecimalsEqual(BigDecimal("50"), balanceOf(2))
        val transaction = transactions().single()
        assertEquals(2, transaction.targetAccountId)
        assertDecimalsEqual(BigDecimal("30"), transaction.targetAmount!!)
    }

    @Test
    fun `transfer to another currency credits the entered target amount`() = dbTest {
        insertAccount(id = 1, balance = BigDecimal("100"))
        insertAccount(id = 2, balance = BigDecimal.ZERO, currency = Currency.getInstance("USD"))
        createViewModel()
        send(SetEditTransactionType(TransactionType.TRANSFER), SetSourceAccountId(1), SetTargetAccountId(2))
        press("100")
        send(SelectTargetAmount)
        press("110")
        advanceUntilIdle()

        save()
        advanceUntilIdle()

        assertDecimalsEqual(BigDecimal.ZERO, balanceOf(1))
        assertDecimalsEqual(BigDecimal("110"), balanceOf(2))
        assertDecimalsEqual(BigDecimal("110"), transactions().single().targetAmount!!)
    }

    @Test
    fun `correction sets the balance and stores the difference`() = dbTest {
        insertAccount(id = 1, balance = BigDecimal("100"))
        createViewModel()
        send(SetEditTransactionType(TransactionType.CORRECTION), SetSourceAccountId(1))
        press("80")
        advanceUntilIdle()

        save()
        advanceUntilIdle()

        assertDecimalsEqual(BigDecimal("80"), balanceOf(1))
        assertDecimalsEqual(-BigDecimal("20"), transactions().single().sourceAmount)
    }

    @Test
    fun `editing expense amount adjusts the balance by the difference`() = dbTest {
        // Balance already includes the original expense of 30
        insertAccount(id = 1, balance = BigDecimal("70"))
        insertCategory(id = 10)
        insertTransaction(Transaction(id = 5, accountId = 1, categoryId = 10, sourceAmount = BigDecimal("30")))
        createViewModel()
        send(AddEditTransactionEvent.SetEditedTransactionId(5))
        advanceUntilIdle()
        assertEquals("30.0", state.amount)

        send(ResetCalculator)
        press("50")
        advanceUntilIdle()
        save()
        advanceUntilIdle()

        assertDecimalsEqual(BigDecimal("50"), balanceOf(1))
        val transaction = transactions().single()
        assertEquals(5, transaction.id)
        assertDecimalsEqual(BigDecimal("50"), transaction.sourceAmount)
    }

    @Test
    fun `editing transfer that swaps its accounts keeps both balances correct`() = dbTest {
        // Balances already include the transfer of 30 from account 1 to account 2
        insertAccount(id = 1, balance = BigDecimal("70"))
        insertAccount(id = 2, balance = BigDecimal("130"))
        insertTransaction(
            Transaction(
                id = 5,
                accountId = 1,
                targetAccountId = 2,
                type = TransactionType.TRANSFER,
                sourceAmount = BigDecimal("30"),
                targetAmount = BigDecimal("30"),
            ),
        )
        createViewModel()
        send(AddEditTransactionEvent.SetEditedTransactionId(5))
        advanceUntilIdle()

        send(SetSourceAccountId(2), SetTargetAccountId(1))
        advanceUntilIdle()
        save()
        advanceUntilIdle()

        assertDecimalsEqual(BigDecimal("130"), balanceOf(1))
        assertDecimalsEqual(BigDecimal("70"), balanceOf(2))
    }

    @Test
    fun `amount of edited transaction uses the decimal separator of the locale`() = dbTest {
        val defaultLocale = Locale.getDefault()
        Locale.setDefault(Locale.GERMANY)
        try {
            // Balance already includes the original expense of 12.5
            insertAccount(id = 1, balance = BigDecimal("87.5"))
            insertCategory(id = 10)
            insertTransaction(Transaction(id = 5, accountId = 1, categoryId = 10, sourceAmount = BigDecimal("12.5")))
            createViewModel()
            send(AddEditTransactionEvent.SetEditedTransactionId(5))
            advanceUntilIdle()
            assertEquals("12,5", state.amount)

            press(".")
            press("<7")
            advanceUntilIdle()
            assertEquals("12,7", state.amount)
            save()
            advanceUntilIdle()

            assertDecimalsEqual(BigDecimal("12.7"), transactions().single().sourceAmount)
            assertDecimalsEqual(BigDecimal("87.3"), balanceOf(1))
        } finally {
            Locale.setDefault(defaultLocale)
        }
    }

    @Test
    fun `large amount of edited transaction has no exponent`() = dbTest {
        insertAccount(id = 1)
        insertCategory(id = 10)
        insertTransaction(Transaction(id = 5, accountId = 1, categoryId = 10, sourceAmount = BigDecimal("12345678")))
        createViewModel()

        send(AddEditTransactionEvent.SetEditedTransactionId(5))
        advanceUntilIdle()

        assertEquals("12345678", state.amount)
    }

    @Test
    fun `correction with only a minus sign is not saved`() = dbTest {
        insertAccount(id = 1, balance = BigDecimal("100"))
        createViewModel()
        send(SetEditTransactionType(TransactionType.CORRECTION), SetSourceAccountId(1), PressNegativeButton)
        advanceUntilIdle()

        save()
        advanceUntilIdle()

        assertEquals(AppText.enter_correct_amount, lastSnackbarResource())
        assertDecimalsEqual(BigDecimal("100"), balanceOf(1))
        assertTrue(transactions().isEmpty())
    }

    @Test
    fun `changing type from the menu resets the category`() = dbTest {
        insertAccount(id = 1, balance = BigDecimal("100"))
        insertCategory(id = 10)
        createViewModel()
        send(SetSourceAccountId(1), SetParentCategoryId(10))
        advanceUntilIdle()

        send(SetEditTransactionType(TransactionType.INCOME), ResetCalculator)
        press("5")
        advanceUntilIdle()
        assertNull(state.parentCategory)
        save()
        advanceUntilIdle()

        assertEquals(AppText.select_correct_category, lastSnackbarResource())
        assertTrue(transactions().isEmpty())
    }

    @Test
    fun `selecting the same type from the menu keeps the category`() = dbTest {
        insertCategory(id = 10)
        createViewModel()
        send(SetParentCategoryId(10))
        advanceUntilIdle()

        send(SetEditTransactionType(TransactionType.EXPENSE))
        advanceUntilIdle()

        assertEquals(10, state.parentCategory?.id)
    }

    @Test
    fun `double tap on save stores the transaction only once`() = dbTest {
        insertAccount(id = 1, balance = BigDecimal("100"))
        insertCategory(id = 10)
        createViewModel()
        send(SetSourceAccountId(1), SetParentCategoryId(10))
        press("25")
        advanceUntilIdle()

        save()
        save()
        advanceUntilIdle()

        assertEquals(1, transactions().size)
        assertDecimalsEqual(BigDecimal("75"), balanceOf(1))
        assertEquals(1, navigateUpCalls)
    }

    @Test
    fun `scheduled transaction is stored with the holiday strategy and does not change the balance`() = dbTest {
        insertAccount(id = 1, balance = BigDecimal("100"))
        insertCategory(id = 10)
        val saturday = LocalDate.now().with(TemporalAdjusters.next(DayOfWeek.SATURDAY))
        createViewModel()
        send(AddEditTransactionEvent.SwitchSchedulingTransaction)
        advanceUntilIdle()
        send(
            AddEditTransactionEvent.SetDateTime(saturday.atTime(12, 0)),
            AddEditTransactionEvent.SetHolidayStrategy(HolidayStrategy.NEXT_WORKING_DAY),
            SetSourceAccountId(1),
            SetParentCategoryId(10),
        )
        press("40")
        advanceUntilIdle()

        save()
        advanceUntilIdle()

        val scheduled = scheduledTransactions().single()
        assertEquals(saturday, scheduled.plannedNextDate)
        assertEquals(saturday.getNextWorkingDate(), scheduled.realNextDate)
        assertDecimalsEqual(BigDecimal("40"), scheduled.sourceAmount)
        assertEquals(saturday.dayOfMonth, scheduled.plannedDayOfMonth)
        assertDecimalsEqual(BigDecimal("100"), balanceOf(1))
        assertTrue(transactions().isEmpty())
    }

    // endregion

    // region Refund

    @Test
    fun `refund is prefilled from the expense`() = dbTest {
        insertAccount(id = 1, balance = BigDecimal("100"))
        insertCategory(id = 10)
        insertCategory(id = 11, parentCategoryId = 10)
        insertTransaction(
            Transaction(id = 5, accountId = 1, categoryId = 11, sourceAmount = BigDecimal("42.5"), comment = "Shoes"),
        )
        createViewModel()

        send(AddEditTransactionEvent.SetRefundedTransactionId(5))
        advanceUntilIdle()

        assertEquals(TransactionType.REFUND, state.transactionType)
        assertEquals("42.5", state.amount)
        assertEquals("Shoes", state.comment)
        assertEquals(1, state.sourceAccount?.id)
        assertEquals(10, state.parentCategory?.id)
        assertEquals(11, state.childCategory?.id)
        // A new transaction is created, the expense itself is not edited
        assertNull(state.editedTransaction)
    }

    @Test
    fun `saving prefilled refund adds a new refund transaction`() = dbTest {
        insertAccount(id = 1, balance = BigDecimal("100"))
        insertCategory(id = 10)
        insertTransaction(Transaction(id = 5, accountId = 1, categoryId = 10, sourceAmount = BigDecimal("40")))
        createViewModel()
        send(AddEditTransactionEvent.SetRefundedTransactionId(5))
        advanceUntilIdle()

        save()
        advanceUntilIdle()

        assertDecimalsEqual(BigDecimal("140"), balanceOf(1))
        val refund = transactions().single { it.id != 5 }
        assertEquals(TransactionType.REFUND, refund.type)
        assertDecimalsEqual(BigDecimal("40"), refund.sourceAmount)
        assertEquals(10, refund.categoryId)
    }

    // endregion

    @Test
    fun `calculator rounds exact decimal halves and guards scaled zero`() = dbTest {
        createViewModel()
        press("1/8=")
        advanceUntilIdle()
        assertEquals("0.12", state.amount)
        press("/0.00=")
        advanceUntilIdle()
        assertEquals("0.00", state.amount)
    }
}
