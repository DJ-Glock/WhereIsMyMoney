package ru.glockapps.whereismymoney.screens.transactions.view

import ru.glockapps.whereismymoney.model.database.entities.Account
import ru.glockapps.whereismymoney.model.database.entities.Category
import ru.glockapps.whereismymoney.model.database.entities.Transaction
import java.math.BigDecimal
import java.time.LocalDate
import java.util.Currency

data class SubcategoryBreakdown(
    val category: Category,
    val amounts: List<Pair<Category, BigDecimal>>,
    val currency: Currency,
)

data class TransactionsState(
    val transactions: List<Transaction> = emptyList(),
    val accounts: List<Account> = emptyList(),
    val categories: List<Category> = emptyList(),

    val searchQuery: String = "",

    /** Shown period (both dates inclusive), null = all time */
    val period: Pair<LocalDate, LocalDate>? = null,

    /** Active parent categories offered in the filter dropdown */
    val filterCategories: List<Category> = emptyList(),
    /** Categories deselected in the filter */
    val excludedCategoryIds: Set<Int> = emptySet(),
    /** Filter makes no sense when screen is opened for a single category */
    val categoryFilterAvailable: Boolean = true,

    /** Active accounts offered in the filter dropdown */
    val filterAccounts: List<Account> = emptyList(),
    /** Accounts deselected in the filter */
    val excludedAccountIds: Set<Int> = emptySet(),
    /** Filter makes no sense when screen is opened for a single account */
    val accountFilterAvailable: Boolean = true,

    val selectedTransaction: Transaction? = null,
    val showingContextMenu: Boolean = false,
    val removingTransaction: Boolean = false,
    val subcategoryBreakdown: SubcategoryBreakdown? = null,
) {
    fun getAccount(id: Int): Account =
        accounts.firstOrNull { it.id == id } ?: Account()

    fun getCategory(id: Int): Category =
        categories.firstOrNull { it.id == id } ?: Category()

    /** Ids of [filterCategories] currently selected in the filter */
    val selectedFilterCategoryIds: Set<Int>
        get() = filterCategories.map { it.id }.filter { it !in excludedCategoryIds }.toSet()

    /** Ids of [filterAccounts] currently selected in the filter */
    val selectedFilterAccountIds: Set<Int>
        get() = filterAccounts.map { it.id }.filter { it !in excludedAccountIds }.toSet()

    /** True when some categories or accounts are hidden by the filter */
    val filterActive: Boolean
        get() = filterCategories.any { it.id in excludedCategoryIds } ||
            filterAccounts.any { it.id in excludedAccountIds }

    val groupedTransactions: Map<LocalDate, List<Transaction>> by lazy {
        transactions.sortedByDescending { it.creationTime }.groupBy { it.creationDate.withDayOfMonth(1) }
    }
}
