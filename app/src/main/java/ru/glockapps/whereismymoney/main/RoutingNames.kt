package ru.glockapps.whereismymoney.main

import kotlinx.serialization.Serializable
import ru.glockapps.whereismymoney.model.enums.category.CategoryType
import ru.glockapps.whereismymoney.model.enums.transaction.TransactionType

sealed class RoutingNames {
    @Serializable
    object AccountsScreen : RoutingNames()

    @Serializable
    data object AddAccountScreen : RoutingNames()

    @Serializable
    data class EditAccountScreen(val accountId: Int) : RoutingNames()

    @Serializable
    object AccountGroupsScreen : RoutingNames()

    @Serializable
    data class AccountTransactionsScreen(val accountId: Int) : RoutingNames()

    @Serializable
    data class CategoryTransactionsScreen(
        val categoryId: Int,
        val accountIds: List<Int> = emptyList(),
    ) : RoutingNames()

    @Serializable
    data class CategoryPeriodTransactionsScreen(
        val categoryId: Int,
        val dateFromEpochDay: Long,
        val dateToEpochDay: Long,
        /** Accounts selected in the statistics filter, empty = all accounts */
        val accountIds: List<Int> = emptyList(),
        val showSubcategoryChart: Boolean = false,
    ) : RoutingNames()

    @Serializable
    object TransactionsScreen : RoutingNames()

    @Serializable
    object ScheduledScreen : RoutingNames()

    @Serializable
    data object DraftsScreen : RoutingNames()

    @Serializable
    object StatisticsScreen : RoutingNames()

    @Serializable
    object SettingsScreen : RoutingNames()

    @Serializable
    data object HelpScreen : RoutingNames()

    @Serializable
    data object CreditsScreen : RoutingNames()

    @Serializable
    data object FxRatesScreen : RoutingNames()

    @Serializable
    object HolidayCalendarScreen : RoutingNames()

    @Serializable
    data object NotificationImportScreen : RoutingNames()

    @Serializable
    data class ReviewBankDraft(val id: String) : RoutingNames()

    /** Accounts opened from the "More" menu, regardless of the first tab mode */
    @Serializable
    object MenuAccountsScreen : RoutingNames()

    /** Categories opened from the "More" menu, regardless of the first tab mode */
    @Serializable
    object MenuCategoriesScreen : RoutingNames()

    @Serializable
    data class AddTransactionForAccountScreen(val accountId: Int, val transactionType: TransactionType) : RoutingNames()

    @Serializable
    data class AddTransactionForCategoryScreen(val categoryId: Int, val transType: TransactionType?) : RoutingNames()

    @Serializable
    data class EditTransaction(val transactionId: Int) : RoutingNames()

    @Serializable
    data class EditScheduledTransaction(val scheduledTransactionId: Int) : RoutingNames()

    @Serializable
    data class RefundTransaction(val expenseTransactionId: Int) : RoutingNames()

    @Serializable
    data class AddCategoryScreen(val categoryType: CategoryType, val position: Int) : RoutingNames()

    @Serializable
    data class EditCategoryScreen(val categoryId: Int, val categoryType: CategoryType) : RoutingNames()

    @Serializable
    data class AddChildCategoryScreen(val categoryType: CategoryType, val parentCategoryId: Int, val position: Int) :
        RoutingNames()

    @Serializable
    data class EditChildCategoryScreen(val categoryId: Int, val parentCategoryId: Int, val categoryType: CategoryType) :
        RoutingNames()
}
