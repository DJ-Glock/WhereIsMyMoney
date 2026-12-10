package ru.glockapps.whereismymoney.screens.transactions.addedit

import ru.glockapps.whereismymoney.model.database.entities.Account
import ru.glockapps.whereismymoney.model.database.entities.AccountGroup
import ru.glockapps.whereismymoney.model.database.entities.Category
import ru.glockapps.whereismymoney.model.database.entities.FxRate
import ru.glockapps.whereismymoney.model.database.entities.ScheduledTransaction
import ru.glockapps.whereismymoney.model.database.entities.Settings
import ru.glockapps.whereismymoney.model.database.entities.Transaction
import ru.glockapps.whereismymoney.model.enums.category.CategoryType
import ru.glockapps.whereismymoney.model.enums.transaction.HolidayStrategy
import ru.glockapps.whereismymoney.model.enums.transaction.IntervalType
import ru.glockapps.whereismymoney.model.enums.transaction.TransactionType
import java.time.LocalDate
import java.time.LocalDateTime

data class AddEditTransactionState(
    val transactionType: TransactionType = TransactionType.EXPENSE,
    val editedTransaction: Transaction? = null,
    val editedScheduledTransaction: ScheduledTransaction? = null,
    val accountId: Int? = null,
    val sourceAccount: Account? = null,
    val targetAccount: Account? = null,
    val parentCategory: Category? = null,
    val childCategory: Category? = null,
    val parentCategories: List<Category> = emptyList(),
    val childCategories: List<Category> = emptyList(),
    val groupsAndAccounts: Map<AccountGroup, List<Account>> = emptyMap(),
    val settings: Settings = Settings(),
    val fxRates: List<FxRate> = emptyList(),

    val calcOperation: String = "",
    val calcOperand: String = "",

    val amount: String = "",
    val targetAmount: String = "",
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
    val enteringTargetAmount: Boolean = false,
    val scheduledTransaction: Boolean = false,
) {
    val categoryType: CategoryType
        get() = when (transactionType) {
            TransactionType.INCOME -> CategoryType.INCOME
            else -> CategoryType.EXPENSE
        }

    val categoriesToChoose: List<Category>
        get() = parentCategories.filter { it.type == categoryType }

    val editingTransaction: Boolean
        get() = editedTransaction != null || editedScheduledTransaction != null
}
