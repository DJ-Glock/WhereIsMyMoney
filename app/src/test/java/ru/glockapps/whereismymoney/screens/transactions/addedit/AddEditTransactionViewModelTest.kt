package ru.glockapps.whereismymoney.screens.transactions.addedit

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.glockapps.whereismymoney.common.ext.getNextWorkingDate
import ru.glockapps.whereismymoney.common.ext.toAmount
import ru.glockapps.whereismymoney.common.models.currency.PriceFormatter.DECIMAL_SEPARATOR
import ru.glockapps.whereismymoney.model.database.entities.FxRate
import ru.glockapps.whereismymoney.model.database.entities.FxRateOverride
import ru.glockapps.whereismymoney.model.database.entities.Holiday
import ru.glockapps.whereismymoney.model.database.entities.ScheduledTransaction
import ru.glockapps.whereismymoney.model.database.entities.Transaction
import ru.glockapps.whereismymoney.model.enums.category.CategoryType
import ru.glockapps.whereismymoney.model.enums.transaction.HolidayStrategy
import ru.glockapps.whereismymoney.model.enums.transaction.TransactionType
import ru.glockapps.whereismymoney.screens.transactions.addedit.AddEditTransactionEvent.AddLine
import ru.glockapps.whereismymoney.screens.transactions.addedit.AddEditTransactionEvent.PressBackspaceButton
import ru.glockapps.whereismymoney.screens.transactions.addedit.AddEditTransactionEvent.PressDivideButton
import ru.glockapps.whereismymoney.screens.transactions.addedit.AddEditTransactionEvent.PressEqualsButton
import ru.glockapps.whereismymoney.screens.transactions.addedit.AddEditTransactionEvent.PressMinusButton
import ru.glockapps.whereismymoney.screens.transactions.addedit.AddEditTransactionEvent.PressMultiplyButton
import ru.glockapps.whereismymoney.screens.transactions.addedit.AddEditTransactionEvent.PressNegativeButton
import ru.glockapps.whereismymoney.screens.transactions.addedit.AddEditTransactionEvent.PressNumericButton
import ru.glockapps.whereismymoney.screens.transactions.addedit.AddEditTransactionEvent.PressPlusButton
import ru.glockapps.whereismymoney.screens.transactions.addedit.AddEditTransactionEvent.RemoveLine
import ru.glockapps.whereismymoney.screens.transactions.addedit.AddEditTransactionEvent.ResetCalculator
import ru.glockapps.whereismymoney.screens.transactions.addedit.AddEditTransactionEvent.SelectLine
import ru.glockapps.whereismymoney.screens.transactions.addedit.AddEditTransactionEvent.SelectRate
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

    private fun save() = send(AddEditTransactionEvent.SaveTransaction)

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
        assertEquals(TransactionSaveState.IDLE, state.saveState)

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
        assertEquals(TransactionSaveState.IDLE, state.saveState)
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
        assertEquals(TransactionSaveState.IDLE, state.saveState)

        send(AddEditTransactionEvent.DismissSubcategoryRequiredDialog)
        advanceUntilIdle()
        assertFalse(state.showingSubcategoryRequiredDialog)

        send(AddEditTransactionEvent.SetChildCategory(child))
        save()
        advanceUntilIdle()

        assertEquals(child.id, transactions().single().categoryId)
        assertDecimalsEqual(BigDecimal("75"), balanceOf(1))
        assertEquals(TransactionSaveState.SAVED, state.saveState)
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
        assertEquals(TransactionSaveState.IDLE, state.saveState)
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
    fun `total previews the expression committed by save without equals`() = dbTest {
        insertAccount(id = 1, balance = BigDecimal("100"))
        insertCategory(id = 10)
        createViewModel()
        send(SetSourceAccountId(1), SetParentCategoryId(10))
        press("10")
        send(AddLine, SetParentCategoryId(10))
        press("20*3")
        advanceUntilIdle()
        val preview = requireNotNull(state.totalAmount)
        assertDecimalsEqual(BigDecimal("70"), preview)
        assertEquals("3", state.amount)

        save()
        advanceUntilIdle()
        assertDecimalsEqual(preview, transactions().sumOf { it.sourceAmount })
        assertDecimalsEqual(BigDecimal("30"), balanceOf(1))
    }

    @Test
    fun `total uses calculator rounding and hides incomplete or invalid results`() = dbTest {
        insertAccount(id = 1)
        insertCategory(id = 10)
        createViewModel()
        send(SetSourceAccountId(1), SetParentCategoryId(10))
        press("10")
        send(AddLine, SetParentCategoryId(10))
        advanceUntilIdle()

        for (expression in listOf("1/", "1/0", "9".repeat(20) + "*2")) {
            send(ResetCalculator)
            press(expression)
            advanceUntilIdle()
            assertNull(state.totalAmount)
            save()
            advanceUntilIdle()
            assertTrue(transactions().isEmpty())
            assertEquals(TransactionSaveState.IDLE, state.saveState)
        }
        send(ResetCalculator)
        press("1/8")
        advanceUntilIdle()
        assertDecimalsEqual(BigDecimal("10.12"), requireNotNull(state.totalAmount))
        send(PressEqualsButton)
        advanceUntilIdle()
        assertDecimalsEqual(BigDecimal("10.12"), requireNotNull(state.totalAmount))
    }

    @Test
    fun `failed second insert rolls back both lines and unlocks the draft for retry`() = dbTest {
        insertAccount(id = 1, balance = BigDecimal("100"))
        insertCategory(id = 10)
        insertCategory(id = 20)
        createViewModel()
        send(SetSourceAccountId(1), SetParentCategoryId(10))
        press("10")
        send(AddLine, SetParentCategoryId(20))
        press("5")
        advanceUntilIdle()
        val draft = state.lines
        db.openHelper.writableDatabase.execSQL(
            """CREATE TRIGGER reject_second BEFORE INSERT ON TRANSACTIONS WHEN NEW.CATEGORY_ID = 20
               BEGIN SELECT RAISE(ABORT, 'second insert failed'); END""",
        )

        save()
        press("9")
        send(AddLine)
        advanceUntilIdle()
        assertEquals(TransactionSaveState.IDLE, state.saveState)
        assertEquals(draft, state.lines)
        assertTrue(transactions().isEmpty())
        assertDecimalsEqual(BigDecimal("100"), balanceOf(1))

        db.openHelper.writableDatabase.execSQL("DROP TRIGGER reject_second")
        press("0")
        save()
        advanceUntilIdle()
        assertEquals(TransactionSaveState.SAVED, state.saveState)
        assertEquals(2, transactions().size)
        assertDecimalsEqual(BigDecimal("40"), balanceOf(1))
    }

    @Test
    fun `navigation waits for resume and stops after the first successful pop`() = dbTest {
        val owner = object : LifecycleOwner {
            override val lifecycle = LifecycleRegistry.createUnsafe(this)
        }
        val lifecycle = owner.lifecycle
        lifecycle.currentState = Lifecycle.State.STARTED
        var attempts = 0
        val navigation = launch {
            lifecycle.navigateAfterSave {
                attempts++
                attempts == 2
            }
        }
        advanceUntilIdle()
        assertEquals(0, attempts)
        lifecycle.currentState = Lifecycle.State.RESUMED
        advanceUntilIdle()
        assertEquals(1, attempts)
        assertTrue(navigation.isActive)

        repeat(2) {
            lifecycle.currentState = Lifecycle.State.STARTED
            advanceUntilIdle()
            lifecycle.currentState = Lifecycle.State.RESUMED
            advanceUntilIdle()
        }
        assertTrue(navigation.isCompleted)
        assertEquals(2, attempts)
    }

    @Test
    fun `validation requests scrolling on every failure even for the active line`() = dbTest {
        insertAccount(id = 1)
        insertCategory(id = 10)
        createViewModel()
        send(SetParentCategoryId(10))
        press("5")
        send(AddLine)
        advanceUntilIdle()
        val second = state.activeLineId
        save()
        advanceUntilIdle()
        assertEquals(state.lines.first().id, state.activeLineId)
        send(SetSourceAccountId(1))
        advanceUntilIdle()

        repeat(2) {
            val previousAttempt = state.validationAttempt
            save()
            advanceUntilIdle()
            assertEquals(second, state.activeLineId)
            assertEquals(previousAttempt + 1, state.validationAttempt)
            assertEquals(AppText.enter_correct_amount, lastSnackbarResource())
        }
        assertTrue(transactions().isEmpty())
    }

    @Test
    fun `expense lines use the same account and save once as independently editable transactions`() = dbTest {
        insertAccount(id = 1, balance = BigDecimal("100"))
        insertAccount(id = 2, balance = BigDecimal("50"))
        insertCategory(id = 10)
        insertCategory(id = 20)
        val child = insertCategory(id = 21, parentCategoryId = 20)
        createViewModel()
        send(SetSourceAccountId(1), SetParentCategoryId(10))
        press("3.15+2")
        send(AddLine, SetParentCategoryId(20), AddEditTransactionEvent.SetChildCategory(child))
        press("4.85")
        send(SetSourceAccountId(2), AddEditTransactionEvent.SetNote("Shared"))
        advanceUntilIdle()
        assertDecimalsEqual(BigDecimal.TEN, requireNotNull(state.totalAmount))
        val timestamp = state.dateTime.withNano(0)
        send(AddEditTransactionEvent.SetDateTime(timestamp))
        save()
        send(RemoveLine(state.activeLineId), AddEditTransactionEvent.SetNote("Too late"))
        save()
        advanceUntilIdle()
        press("7")
        send(AddLine)
        save()
        advanceUntilIdle()
        assertEquals("Shared", state.comment)
        assertEquals(2, state.lines.size)
        assertDecimalsEqual(BigDecimal.TEN, requireNotNull(state.totalAmount))

        val rows = transactions()
        assertEquals(2, rows.size)
        val first = rows.single { it.categoryId == 10 }
        val second = rows.single { it.categoryId == 21 }
        assertTrue(first.id != second.id)
        assertTrue(rows.all { it.accountId == 2 && it.comment == "Shared" && it.creationTime == timestamp })
        assertDecimalsEqual(BigDecimal("5.15"), first.sourceAmount)
        assertDecimalsEqual(BigDecimal("4.85"), second.sourceAmount)
        assertDecimalsEqual(BigDecimal("100"), balanceOf(1))
        assertDecimalsEqual(BigDecimal("40"), balanceOf(2))
        assertEquals(TransactionSaveState.SAVED, state.saveState)

        createViewModel()
        send(AddEditTransactionEvent.SetEditedTransactionId(second.id))
        advanceUntilIdle()
        send(AddLine, ResetCalculator)
        press("1")
        advanceUntilIdle()
        assertEquals(1, state.lines.size)
        save()
        advanceUntilIdle()
        assertEquals(first, transactions().single { it.id == first.id })
        assertDecimalsEqual(BigDecimal("43.85"), balanceOf(2))
    }

    @Test
    fun `each line requires a valid amount category and any active subcategory before any write`() = dbTest {
        insertAccount(id = 1, balance = BigDecimal("100"))
        insertCategory(id = 10)
        insertCategory(id = 20)
        val child = insertCategory(id = 21, parentCategoryId = 20)
        createViewModel()
        send(SetSourceAccountId(1), SetParentCategoryId(10))
        press("15")
        send(AddLine)
        advanceUntilIdle()
        save()
        assertEquals(AppText.enter_correct_amount, lastSnackbarResource())
        press("5")
        save()
        assertEquals(AppText.select_correct_category, lastSnackbarResource())
        send(SetParentCategoryId(20), SelectLine(0))
        save()
        advanceUntilIdle()
        assertTrue(state.showingSubcategoryRequiredDialog)
        assertEquals(20, state.activeLine.parentCategoryId)
        assertTrue(state.childrenOf(state.lines.first()).isEmpty())
        assertTrue(transactions().isEmpty())
        assertDecimalsEqual(BigDecimal("100"), balanceOf(1))
        assertEquals(TransactionSaveState.IDLE, state.saveState)

        send(AddEditTransactionEvent.DismissSubcategoryRequiredDialog, AddEditTransactionEvent.SetChildCategory(child))
        save()
        advanceUntilIdle()
        assertEquals(setOf(10, 21), transactions().map { it.categoryId }.toSet())
        assertDecimalsEqual(BigDecimal("80"), balanceOf(1))
    }

    @Test
    fun `removing a middle income line keeps the selected line and calculator independent`() = dbTest {
        insertAccount(id = 1)
        insertCategory(id = 30, type = CategoryType.INCOME)
        createViewModel()
        send(SetEditTransactionType(TransactionType.INCOME), SetSourceAccountId(1), SetParentCategoryId(30))
        press("1")
        send(AddLine)
        press("99")
        advanceUntilIdle()
        val middle = state.activeLineId
        send(AddLine, SetParentCategoryId(30))
        press("3")
        send(RemoveLine(middle), RemoveLine(0))
        press(".5")
        send(SelectLine(0))
        press("0")
        advanceUntilIdle()
        assertEquals(2, state.lines.size)
        assertDecimalsEqual(BigDecimal("13.5"), requireNotNull(state.totalAmount))
        save()
        advanceUntilIdle()
        assertEquals(2, transactions().size)
        assertTrue(transactions().all { it.type == TransactionType.INCOME })
        assertDecimalsEqual(BigDecimal("13.5"), balanceOf(1))
    }

    @Test
    fun `multiple lines only apply to new unscheduled income or expenses`() = dbTest {
        createViewModel()
        send(AddLine, SetEditTransactionType(TransactionType.TRANSFER), AddEditTransactionEvent.SwitchSchedulingTransaction)
        advanceUntilIdle()
        assertEquals(TransactionType.EXPENSE, state.transactionType)
        assertFalse(state.scheduledTransaction)
        send(RemoveLine(state.activeLineId), AddEditTransactionEvent.SwitchSchedulingTransaction, AddLine)
        advanceUntilIdle()
        assertTrue(state.scheduledTransaction)
        assertEquals(1, state.lines.size)
        send(AddEditTransactionEvent.SwitchSchedulingTransaction)
        for (type in listOf(TransactionType.REFUND, TransactionType.TRANSFER, TransactionType.CORRECTION)) {
            send(SetEditTransactionType(type), AddLine)
            advanceUntilIdle()
            assertFalse(state.canAddLines)
            assertEquals(1, state.lines.size)
        }
    }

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
        assertEquals(TransactionSaveState.SAVED, state.saveState)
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

    private val eur = Currency.getInstance("EUR")
    private val usd = Currency.getInstance("USD")

    private suspend fun TestScope.startTransfer() {
        insertAccount(id = 1, balance = BigDecimal("100"), currency = eur)
        insertAccount(id = 2, currency = usd)
        createViewModel()
        send(SetEditTransactionType(TransactionType.TRANSFER), SetSourceAccountId(1), SetTargetAccountId(2))
    }

    @Test
    fun `transfer uses override and only reloads when either account changes`() = dbTest {
        db.fxRateDao().insert(FxRate(baseCcy = eur, targetCcy = usd, rate = BigDecimal("2")))
        db.fxRateOverrideDao().insert(listOf(FxRateOverride(baseCcy = eur, targetCcy = usd, rate = BigDecimal("1.25"))))
        insertAccount(id = 3, currency = eur)
        insertAccount(id = 4, currency = usd)
        startTransfer()
        press("10")
        advanceUntilIdle()
        assertEquals("1${DECIMAL_SEPARATOR}25", state.rate)
        assertDecimalsEqual(BigDecimal("12.50"), state.targetAmount.toAmount())

        send(SelectRate)
        press("1.234567899")
        advanceUntilIdle()
        assertEquals("1${DECIMAL_SEPARATOR}23456789", state.rate)
        assertDecimalsEqual(BigDecimal("12.35"), state.targetAmount.toAmount())
        db.fxRateOverrideDao().deletePair(eur, usd)
        advanceUntilIdle()
        send(SetTargetAccountId(2), AddEditTransactionEvent.SelectAmount)
        press("0")
        advanceUntilIdle()
        assertEquals("1${DECIMAL_SEPARATOR}23456789", state.rate)
        assertDecimalsEqual(BigDecimal("123.46"), state.targetAmount.toAmount())

        send(SetSourceAccountId(3))
        advanceUntilIdle()
        assertEquals("2", state.rate)
        assertDecimalsEqual(BigDecimal("200"), state.targetAmount.toAmount())
        send(SelectRate)
        press("3")
        send(SetTargetAccountId(4))
        advanceUntilIdle()
        assertEquals("2", state.rate)
        assertDecimalsEqual(BigDecimal("200"), state.targetAmount.toAmount())
    }

    @Test
    fun `latest direct quote wins regardless of insertion order and reverse pair`() = dbTest {
        db.fxRateDao().insert(
            listOf(
                FxRate(baseCcy = eur, targetCcy = usd, rate = BigDecimal("1.125")),
                FxRate(date = LocalDate.now().minusDays(1), baseCcy = eur, targetCcy = usd, rate = BigDecimal("2")),
                FxRate(baseCcy = usd, targetCcy = eur, rate = BigDecimal("0.8")),
            ),
        )
        startTransfer()
        press("1")
        advanceUntilIdle()
        assertEquals("1${DECIMAL_SEPARATOR}125", state.rate)
        assertDecimalsEqual(BigDecimal("1.12"), state.targetAmount.toAmount())
        save()
        advanceUntilIdle()
        assertDecimalsEqual(BigDecimal("1.125"), transactions().single().fxRate!!)
        assertDecimalsEqual(BigDecimal("1.12"), balanceOf(2))
        assertDecimalsEqual(BigDecimal("99"), balanceOf(1))
    }

    @Test
    fun `no quote defaults to one and rate calculator preserves fractional digits`() = dbTest {
        startTransfer()
        press("100")
        advanceUntilIdle()
        assertEquals("1", state.rate)
        assertDecimalsEqual(BigDecimal("100"), state.targetAmount.toAmount())
        send(SelectRate)
        press("1/3=")
        advanceUntilIdle()
        assertEquals("0${DECIMAL_SEPARATOR}33333333", state.rate)
        assertDecimalsEqual(BigDecimal("33.33"), state.targetAmount.toAmount())
        send(ResetCalculator)
        press("0")
        save()
        advanceUntilIdle()
        assertEquals("", state.targetAmount)
        assertTrue(transactions().isEmpty())
        assertEquals(AppText.settings_fx_override_invalid_rate, lastSnackbarResource())
        send(AddEditTransactionEvent.PressDecimalSeparatorButton)
        press("255<")
        save()
        advanceUntilIdle()
        assertDecimalsEqual(BigDecimal("25"), transactions().single().targetAmount!!)
        assertTrue(db.fxRateOverrideDao().selectAllOnce().isEmpty())
    }

    @Test
    fun `cancelling a target calculation keeps the exact quote instead of deriving it from cents`() = dbTest {
        startTransfer()
        press("1")
        send(SelectRate)
        press("1.125")
        send(SelectTargetAmount)
        press("++")
        advanceUntilIdle()

        assertEquals("1${DECIMAL_SEPARATOR}125", state.rate)
        assertDecimalsEqual(BigDecimal("1.12"), state.targetAmount.toAmount())
        save()
        advanceUntilIdle()
        assertDecimalsEqual(BigDecimal("1.125"), transactions().single().fxRate!!)
    }

    @Test
    fun `switching fields restores the quote and target after an incomplete or invalid calculation`() = dbTest {
        startTransfer()
        press("1")
        send(SelectRate)
        press("1.125")
        advanceUntilIdle()

        for (calculation in listOf("+", "/0")) {
            send(SelectTargetAmount)
            press(calculation)
            send(AddEditTransactionEvent.SelectAmount)
            advanceUntilIdle()
            assertEquals("1${DECIMAL_SEPARATOR}125", state.rate)
            assertDecimalsEqual(BigDecimal("1.12"), state.targetAmount.toAmount())
            assertEquals("", state.calcOperand)
        }

        press("0")
        advanceUntilIdle()
        assertDecimalsEqual(BigDecimal("11.25"), state.targetAmount.toAmount())
    }

    @Test
    fun `rate arithmetic preserves downloaded precision beyond the manual input limit`() = dbTest {
        db.fxRateDao().insert(FxRate(baseCcy = eur, targetCcy = usd, rate = BigDecimal("0.0000000125")))
        startTransfer()
        press("100000000")
        advanceUntilIdle()
        send(SelectRate)
        for (operation in listOf("*1=", "/1=", "+0=", "-0=")) {
            press(operation)
            advanceUntilIdle()
            assertEquals("0${DECIMAL_SEPARATOR}0000000125", state.rate)
            assertDecimalsEqual(BigDecimal("1.25"), state.targetAmount.toAmount())
        }

        press("/2=")
        save()
        advanceUntilIdle()
        val stored = transactions().single()
        assertDecimalsEqual(BigDecimal("0.00000000625"), stored.fxRate!!)
        assertDecimalsEqual(BigDecimal("0.62"), stored.targetAmount!!)
    }

    @Test
    fun `a quote arriving during a source calculation uses the original amount until equals`() = dbTest {
        db.fxRateDao().insert(FxRate(baseCcy = eur, targetCcy = usd, rate = BigDecimal("1.125")))
        startTransfer()
        press("10+2")
        advanceUntilIdle()
        assertDecimalsEqual(BigDecimal("11.25"), state.targetAmount.toAmount())

        press("<+")
        advanceUntilIdle()
        assertEquals("10", state.amount)
        assertDecimalsEqual(BigDecimal("11.25"), state.targetAmount.toAmount())
        press("+1=")
        advanceUntilIdle()
        assertDecimalsEqual(BigDecimal("12.38"), state.targetAmount.toAmount())
    }

    @Test
    fun `dividing a tiny quote before entering the amount keeps a nonzero repeating result`() = dbTest {
        db.fxRateDao().insert(FxRate(baseCcy = eur, targetCcy = usd, rate = BigDecimal("0.0000000001")))
        startTransfer()
        advanceUntilIdle()
        send(SelectRate)
        press("/3=")
        send(AddEditTransactionEvent.SelectAmount)
        press("10000000000")
        advanceUntilIdle()
        assertDecimalsEqual(BigDecimal("0.33"), state.targetAmount.toAmount())
    }

    @Test
    fun `entering the target first keeps it through all source digits and saves the implied quote`() = dbTest {
        startTransfer()
        advanceUntilIdle()
        send(SelectTargetAmount)
        press("110")
        send(AddEditTransactionEvent.SelectAmount)
        press("100")
        advanceUntilIdle()

        assertEquals("110", state.targetAmount)
        assertEquals("1${DECIMAL_SEPARATOR}1", state.rate)
        save()
        advanceUntilIdle()
        assertDecimalsEqual(BigDecimal("1.1"), transactions().single().fxRate!!)
        assertDecimalsEqual(BigDecimal("110"), balanceOf(2))
    }

    @Test
    fun `a target entered before the quote loads survives a fractional source until a manual rate replaces it`() = dbTest {
        startTransfer()
        send(SelectTargetAmount)
        press("1.25")
        send(AddEditTransactionEvent.SelectAmount)
        press("0.5")
        advanceUntilIdle()
        assertEquals("2${DECIMAL_SEPARATOR}5", state.rate)
        assertDecimalsEqual(BigDecimal("1.25"), state.targetAmount.toAmount())

        send(SelectRate)
        press("3")
        send(AddEditTransactionEvent.SelectAmount)
        press("5")
        advanceUntilIdle()
        assertDecimalsEqual(BigDecimal("1.65"), state.targetAmount.toAmount())
    }

    @Test
    fun `Arabic decimal separator works for both keypad limits and stored transfer amounts`() = dbTest {
        val originalLocale = Locale.getDefault()
        Locale.setDefault(Locale.forLanguageTag("ar-EG-u-nu-arab"))
        try {
            assertEquals("\u066B", DECIMAL_SEPARATOR)
            startTransfer()
            advanceUntilIdle()
            press("10.253")
            send(SelectRate)
            press("1.234567899")
            advanceUntilIdle()
            assertEquals("10\u066B25", state.amount)
            assertEquals("1\u066B23456789", state.rate)
            assertEquals("12\u066B65", state.targetAmount)

            save()
            advanceUntilIdle()
            val stored = transactions().single()
            assertDecimalsEqual(BigDecimal("10.25"), stored.sourceAmount)
            assertDecimalsEqual(BigDecimal("1.23456789"), stored.fxRate!!)
            assertDecimalsEqual(BigDecimal("12.65"), stored.targetAmount!!)
        } finally {
            Locale.setDefault(originalLocale)
        }
    }

    @Test
    fun `manual input wins over pending lookup and switching to same currency clears conversion`() = dbTest {
        insertAccount(id = 3, currency = eur)
        startTransfer()
        press("10")
        send(SelectRate)
        press("2")
        advanceUntilIdle()
        assertEquals("2", state.rate)
        assertDecimalsEqual(BigDecimal("20"), state.targetAmount.toAmount())
        send(SetTargetAccountId(3), SetTargetAccountId(2), SetTargetAccountId(3))
        advanceUntilIdle()
        assertEquals("", state.rate)
        assertEquals("", state.targetAmount)
        assertEquals(TransactionField.AMOUNT, state.activeField)
        save()
        advanceUntilIdle()
        assertDecimalsEqual(BigDecimal.TEN, balanceOf(3))
        val stored = transactions().single()
        assertNull(stored.fxRate)
        assertEquals(eur, stored.sourceCurrency)
        assertEquals(eur, stored.targetCurrency)
        assertDecimalsEqual(stored.sourceAmount, stored.targetAmount!!)
        assertTrue(db.fxRateOverrideDao().selectAllOnce().isEmpty())
        assertTrue(db.fxRateDao().getFxRatesForDate(LocalDate.now()).isEmpty())
    }

    @Test
    fun `editing transfer clears stored quote when source changes to target currency`() = dbTest {
        insertAccount(id = 1, currency = eur)
        insertAccount(id = 2, currency = usd, balance = BigDecimal("1.12"))
        insertAccount(id = 3, currency = usd, balance = BigDecimal.TEN)
        insertTransaction(
            Transaction(
                id = 5, accountId = 1, targetAccountId = 2, type = TransactionType.TRANSFER,
                sourceAmount = BigDecimal.ONE, targetAmount = BigDecimal("1.12"),
                sourceCurrency = eur, targetCurrency = usd, fxRate = BigDecimal("1.125"),
            ),
        )
        createViewModel()
        send(AddEditTransactionEvent.SetEditedTransactionId(5))
        advanceUntilIdle()
        assertEquals("1${DECIMAL_SEPARATOR}125", state.rate)
        send(SetSourceAccountId(3))
        advanceUntilIdle()
        assertEquals("", state.rate)
        save()
        advanceUntilIdle()
        val stored = transactions().single()
        assertNull(stored.fxRate)
        assertEquals(usd, stored.sourceCurrency)
        assertEquals(usd, stored.targetCurrency)
        assertDecimalsEqual(BigDecimal.ONE, stored.targetAmount!!)
        assertDecimalsEqual(BigDecimal.ONE, balanceOf(2))
    }

    @Test
    fun `editing a scheduled transfer clears stored quote for same currency`() = dbTest {
        insertAccount(id = 1, currency = eur)
        insertAccount(id = 2, currency = usd)
        insertAccount(id = 3, currency = eur)
        insertScheduled(
            ScheduledTransaction(
                id = 5, accountId = 1, targetAccountId = 2, type = TransactionType.TRANSFER,
                sourceAmount = BigDecimal.TEN, targetAmount = BigDecimal("12"),
                sourceCurrency = eur, targetCurrency = usd, fxRate = BigDecimal("1.2"),
            ),
        )
        createViewModel()
        send(AddEditTransactionEvent.SetEditedScheduledTransactionId(5))
        advanceUntilIdle()
        send(SetTargetAccountId(3))
        advanceUntilIdle()
        save()
        advanceUntilIdle()
        val stored = scheduledTransactions().single()
        assertNull(stored.fxRate)
        assertDecimalsEqual(BigDecimal.TEN, stored.targetAmount!!)
    }

    @Test
    fun `editing an existing transfer derives its rate without replacing historical amounts`() = dbTest {
        insertAccount(id = 1, currency = eur)
        insertAccount(id = 2, currency = usd)
        db.fxRateDao().insert(FxRate(baseCcy = eur, targetCcy = usd, rate = BigDecimal("2")))
        insertTransaction(
            Transaction(
                id = 5, accountId = 1, targetAccountId = 2, type = TransactionType.TRANSFER,
                sourceAmount = BigDecimal("100"), targetAmount = BigDecimal("110"),
                sourceCurrency = eur, targetCurrency = usd,
            ),
        )
        createViewModel()
        send(AddEditTransactionEvent.SetEditedTransactionId(5))
        advanceUntilIdle()
        assertEquals("1${DECIMAL_SEPARATOR}1", state.rate)
        save()
        advanceUntilIdle()
        assertDecimalsEqual(BigDecimal("110"), transactions().single().targetAmount!!)
    }

    @Test
    fun `scheduled transfer converts an existing amount and preserves the downloaded precision`() = dbTest {
        db.fxRateDao().insert(FxRate(baseCcy = eur, targetCcy = usd, rate = BigDecimal("0.0000000125")))
        startTransfer()
        send(AddEditTransactionEvent.SwitchSchedulingTransaction)
        press("100000000")
        advanceUntilIdle()
        assertDecimalsEqual(BigDecimal("1.25"), state.targetAmount.toAmount())
        save()
        advanceUntilIdle()
        assertDecimalsEqual(BigDecimal("0.0000000125"), scheduledTransactions().single().fxRate!!)
        assertDecimalsEqual(BigDecimal("1.25"), scheduledTransactions().single().targetAmount!!)
        assertDecimalsEqual(BigDecimal.ZERO, balanceOf(2))
    }

    @Test
    fun `manually entered target remains exact even for a tiny implied rate`() = dbTest {
        startTransfer()
        advanceUntilIdle()
        press("100000000")
        send(SelectTargetAmount)
        press("0.01")
        advanceUntilIdle()
        assertEquals("0${DECIMAL_SEPARATOR}0000000001", state.rate)
        save()
        advanceUntilIdle()
        assertDecimalsEqual(BigDecimal("0.01"), balanceOf(2))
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
    fun `correction replaces a balance that has more decimals than the main currency`() = dbTest {
        insertAccount(id = 1, balance = BigDecimal("1.235"))
        createViewModel()
        send(SetEditTransactionType(TransactionType.CORRECTION), SetSourceAccountId(1))
        press("1")
        advanceUntilIdle()

        save()
        advanceUntilIdle()

        assertDecimalsEqual(BigDecimal("1"), balanceOf(1))
        assertDecimalsEqual(BigDecimal("-0.235"), transactions().single().sourceAmount)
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
        assertEquals(TransactionSaveState.SAVED, state.saveState)
    }

    @Test
    fun `scheduled transfer uses the source country and recalculates on edit`() = dbTest {
        val source = insertAccount(id = 1)
        val target = insertAccount(id = 2)
        db.accountDao().update(source.copy(countryCode = "DE"))
        db.accountDao().update(target.copy(countryCode = "FR"))
        val friday = LocalDate.now().with(TemporalAdjusters.next(DayOfWeek.FRIDAY))
        db.holidayDao().insert(Holiday("DE", friday))
        db.holidayDao().insert(Holiday("FR", friday.plusDays(3)))
        createViewModel()
        send(SetEditTransactionType(TransactionType.TRANSFER), AddEditTransactionEvent.SwitchSchedulingTransaction)
        advanceUntilIdle()
        send(
            SetSourceAccountId(1),
            SetTargetAccountId(2),
            AddEditTransactionEvent.SetDateTime(friday.atTime(12, 0)),
            AddEditTransactionEvent.SetHolidayStrategy(HolidayStrategy.NEXT_WORKING_DAY),
        )
        press("40")
        advanceUntilIdle()
        save()
        advanceUntilIdle()
        val scheduled = scheduledTransactions().single()
        assertEquals(friday, scheduled.plannedNextDate)
        assertEquals(friday.plusDays(3), scheduled.realNextDate)

        createViewModel()
        send(AddEditTransactionEvent.SetEditedScheduledTransactionId(scheduled.id))
        advanceUntilIdle()
        send(AddEditTransactionEvent.SetHolidayStrategy(HolidayStrategy.SAME_DAY))
        advanceUntilIdle()
        save()
        advanceUntilIdle()
        assertEquals(friday, scheduledTransactions().single().realNextDate)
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
    fun `a prefilled refund keeps the archived subcategory of its expense`() = dbTest {
        insertAccount(id = 1)
        insertCategory(id = 10)
        val child = insertCategory(id = 11, parentCategoryId = 10)
        insertTransaction(Transaction(id = 5, accountId = 1, categoryId = 11, sourceAmount = BigDecimal("40")))
        db.categoryDao().update(child.copy(archived = true))
        createViewModel()
        send(AddEditTransactionEvent.SetRefundedTransactionId(5))
        advanceUntilIdle()
        save()
        advanceUntilIdle()

        assertEquals(11, transactions().single { it.type == TransactionType.REFUND }.categoryId)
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
