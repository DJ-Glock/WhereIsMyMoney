package ru.glockapps.whereismymoney.screens.transactions.add

import ru.glockapps.whereismymoney.model.database.entities.Account
import ru.glockapps.whereismymoney.model.database.entities.AccountGroup
import ru.glockapps.whereismymoney.model.database.entities.Category
import ru.glockapps.whereismymoney.model.enums.category.CategoryType
import ru.glockapps.whereismymoney.model.enums.transaction.TransactionType
import java.time.LocalDateTime

data class AddTransactionState(
    val transactionType: TransactionType = TransactionType.EXPENSE,
    val accountId: Int? = null,

    val sourceAccount: Account? = null,
    val targetAccount: Account? = null,
    val selectedCategory: Category? = null,
    val selectedChildCategory: Category? = null,
    val parentCategories: List<Category> = emptyList(),
    val childCategories: List<Category> = emptyList(),
    val groupsAndAccounts: Map<AccountGroup, List<Account>> = emptyMap(),

    val calcOperation: String = "",
    val calcOperand: String = "",

    val amount: String = "",
    val targetAmount: String = "",
    val comment: String = "",
    val dateTime: LocalDateTime = LocalDateTime.now(),

    val showingContextMenu: Boolean = false,
    val showingCategoriesPopup: Boolean = false,
    val showingDatePicker: Boolean = false,
    val showingTimePicker: Boolean = false,
    val choosingSourceAccount: Boolean = false,
    val choosingTargetAccount: Boolean = false,
    val enteringTargetAmount: Boolean = false,
) {
    val categoryType: CategoryType
        get() = when (transactionType) {
            TransactionType.INCOME -> CategoryType.INCOME
            else -> CategoryType.EXPENSE
        }

    val categoriesToChoose: List<Category>
        get() = parentCategories.filter { it.type == categoryType }
}
