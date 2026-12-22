package ru.glockapps.whereismymoney.screens.transactions.addedit

import ru.glockapps.whereismymoney.common.ext.divideAmount
import ru.glockapps.whereismymoney.common.ext.divideTransferRate
import ru.glockapps.whereismymoney.common.ext.fitsIntegerLimit
import ru.glockapps.whereismymoney.common.ext.isZero
import ru.glockapps.whereismymoney.common.ext.normalizeDecimalSeparator
import ru.glockapps.whereismymoney.common.ext.round
import ru.glockapps.whereismymoney.common.ext.toAmount
import ru.glockapps.whereismymoney.common.models.currency.PriceFormatter.MAX_DECIMAL_LENGTH
import ru.glockapps.whereismymoney.model.database.entities.Account
import ru.glockapps.whereismymoney.model.database.entities.AccountGroup
import ru.glockapps.whereismymoney.model.database.entities.Category
import ru.glockapps.whereismymoney.model.database.entities.FxRate
import ru.glockapps.whereismymoney.model.database.entities.ScheduledTransaction
import ru.glockapps.whereismymoney.model.database.entities.Settings
import ru.glockapps.whereismymoney.model.database.entities.Transaction
import ru.glockapps.whereismymoney.model.defaults.Constants.DIVIDE_SYMBOL
import ru.glockapps.whereismymoney.model.defaults.Constants.MINUS_SYMBOL
import ru.glockapps.whereismymoney.model.defaults.Constants.MULTIPLY_SYMBOL
import ru.glockapps.whereismymoney.model.defaults.Constants.PLUS_SYMBOL
import ru.glockapps.whereismymoney.model.enums.category.CategoryType
import ru.glockapps.whereismymoney.model.enums.transaction.HolidayStrategy
import ru.glockapps.whereismymoney.model.enums.transaction.IntervalType
import ru.glockapps.whereismymoney.model.enums.transaction.TransactionType
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime

enum class TransactionField { AMOUNT, RATE, TARGET_AMOUNT }
enum class TransactionSaveState { IDLE, SAVING, SAVED, DRAFT_UNAVAILABLE }

data class TransactionLine(
    val id: Int = 0,
    val parentCategoryId: Int? = null,
    val childCategory: Category? = null,
    val amount: String = "",
)

data class AddEditTransactionState(
    val transactionType: TransactionType = TransactionType.EXPENSE,
    val editedTransaction: Transaction? = null,
    val editedScheduledTransaction: ScheduledTransaction? = null,
    val accountId: Int? = null,
    val sourceAccount: Account? = null,
    val targetAccount: Account? = null,
    val lines: List<TransactionLine> = listOf(TransactionLine()),
    val activeLineId: Int = 0,
    val validationAttempt: Int = 0,
    val parentCategories: List<Category> = emptyList(),
    val childrenByParent: Map<Int, List<Category>> = emptyMap(),
    val groupsAndAccounts: Map<AccountGroup, List<Account>> = emptyMap(),
    val settings: Settings = Settings(),
    val fxRates: List<FxRate> = emptyList(),

    val calcOperation: String = "",
    val calcOperand: String = "",

    val targetAmount: String = "",
    // A target entered first stays fixed while the user types the entire source amount.
    val keepTargetAmount: Boolean = false,
    val comment: String = "",
    val dateTime: LocalDateTime = LocalDateTime.now(),
    val plannedDate: LocalDate = LocalDate.now(),
    val repeatCount: String = "0",
    val intervalCount: String = "1",
    val intervalType: IntervalType = IntervalType.MONTH,
    val holidayStrategy: HolidayStrategy = HolidayStrategy.SAME_DAY,

    val choosingCreationDate: Boolean = false,
    val choosingPlannedDate: Boolean = false,
    val showingContextMenu: Boolean = false,
    val showingCategoriesPopup: Boolean = false,
    val showingSubcategoryRequiredDialog: Boolean = false,
    val showingDatePicker: Boolean = false,
    val showingTimePicker: Boolean = false,
    val choosingSourceAccount: Boolean = false,
    val choosingTargetAccount: Boolean = false,
    val activeField: TransactionField = TransactionField.AMOUNT,
    val rate: String = "",
    val scheduledTransaction: Boolean = false,
    val saveState: TransactionSaveState = TransactionSaveState.IDLE,
    val bankDraftId: String? = null,
) {
    val activeLine: TransactionLine get() = lines.first { it.id == activeLineId }
    val amount: String get() = activeLine.amount
    val childCategory: Category? get() = activeLine.childCategory
    val parentCategory: Category? get() = parentOf(activeLine)

    val totalAmount: BigDecimal?
        get() {
            val pending = activeField == TransactionField.AMOUNT && calcOperand.isNotEmpty()
            val active = if (pending) {
                calculationResult()?.takeIf { it.fitsIntegerLimit() } ?: return null
            } else {
                amount.toAmount()
            }
            return lines.sumOf { if (it.id == activeLineId) active else it.amount.toAmount() }
        }

    internal fun activeAmount(): String = when (activeField) {
        TransactionField.AMOUNT -> amount
        TransactionField.RATE -> rate
        TransactionField.TARGET_AMOUNT -> targetAmount
    }

    /** Preview and commit use the same operands, precision and rounding. */
    internal fun calculationResult(): BigDecimal? {
        val input = activeAmount()
        if (calcOperand.isEmpty() || input.isEmpty()) return null

        val isRate = activeField == TransactionField.RATE
        fun parse(value: String) = if (isRate) value.rateValue() else value.toAmount()
        val left = parse(calcOperand)
        val right = parse(input)
        val result = when (calcOperation) {
            PLUS_SYMBOL -> left + right
            MINUS_SYMBOL -> left - right
            MULTIPLY_SYMBOL -> left * right
            DIVIDE_SYMBOL -> when {
                right.isZero() -> return null
                isRate -> left.divideTransferRate(right, amount.toAmount())
                else -> left.divideAmount(right)
            }
            else -> return null
        }
        return if (isRate) result else result.round(MAX_DECIMAL_LENGTH)
    }

    val canAddLines: Boolean
        get() = bankDraftId == null && !editingTransaction && !scheduledTransaction &&
            (transactionType == TransactionType.EXPENSE || transactionType == TransactionType.INCOME)

    fun parentOf(line: TransactionLine) = parentCategories.firstOrNull { it.id == line.parentCategoryId }

    fun childrenOf(line: TransactionLine) = childrenByParent[line.parentCategoryId].orEmpty()

    val categoryType: CategoryType
        get() = when (transactionType) {
            TransactionType.INCOME -> CategoryType.INCOME
            else -> CategoryType.EXPENSE
        }

    val categoriesToChoose: List<Category>
        get() = parentCategories.filter { !it.archived && it.type == categoryType }

    val editingTransaction: Boolean
        get() = editedTransaction != null || editedScheduledTransaction != null
}

internal fun String.rateValue() = normalizeDecimalSeparator().toBigDecimalOrNull() ?: BigDecimal.ZERO
