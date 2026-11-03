package ru.glockapps.whereismymoney.screens.transactions.view

import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import ru.glockapps.whereismymoney.common.ext.round
import ru.glockapps.whereismymoney.main.WhereIsMyMoneyViewModel
import ru.glockapps.whereismymoney.model.database.AppDatabase
import ru.glockapps.whereismymoney.model.database.entities.Category
import ru.glockapps.whereismymoney.model.database.entities.Transaction
import ru.glockapps.whereismymoney.model.enums.category.CategoryType
import ru.glockapps.whereismymoney.model.enums.transaction.TransactionType
import java.time.LocalDate
import javax.inject.Inject

@HiltViewModel
class TransactionsViewModel @Inject constructor(appDatabase: AppDatabase) : WhereIsMyMoneyViewModel(appDatabase) {

    private val accountDao = appDatabase.accountDao()
    private val categoryDao = appDatabase.categoryDao()
    private val transactionDao = appDatabase.transactionDao()

    private val accounts = accountDao.selectAllAccounts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    private val categories = categoryDao.selectAllCategories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    private val sourceAccountId = MutableStateFlow<Int?>(null)
    private val categoryId = MutableStateFlow<Int?>(null)
    /** Date range (inclusive): first = date from, second = date to. null = all time */
    private val period = MutableStateFlow<Pair<LocalDate, LocalDate>?>(null)

    private val searchQuery = MutableStateFlow("")

    /** Categories user deselected in the filter. Empty = all transactions are shown. */
    private val excludedCategoryIds = MutableStateFlow<Set<Int>>(emptySet())

    private data class CategoryFilter(
        val categories: List<Category>,
        val excludedCategoryIds: Set<Int>,
        val available: Boolean,
    )

    private val categoryFilter = combine(
        categoryDao.selectActiveParentCategories(),
        excludedCategoryIds,
        categoryId,
    ) { categories, excluded, categoryId ->
        // No type switch on this screen, so expenses go first, then incomes
        val sorted = categories.sortedWith(compareBy({ it.type != CategoryType.EXPENSE }, { it.position }))
        CategoryFilter(sorted, excluded, available = categoryId == null)
    }

    private val _state = MutableStateFlow(TransactionsState())

    private data class Filter(
        val accountId: Int?,
        val categoryId: Int?,
        val period: Pair<LocalDate, LocalDate>?,
        val query: String,
    )

    /**
     * Single source of transactions for the screen, limited to the selected period (if any).
     * When the search query is long enough, the SQL search is used (scoped to the account/category filter,
     * if any); otherwise falls back to the regular category/account/all queries.
     * All filtering is done in SQL.
     */
    @OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
    private val transactions = combine(
        sourceAccountId,
        categoryId,
        period,
        searchQuery
            .map { it.trim() }
            // Debounce only real searches, so initial load and clearing the field are instant
            .debounce { if (it.length >= MIN_SEARCH_QUERY_LENGTH) SEARCH_DEBOUNCE_MS else 0L }
            .distinctUntilChanged(),
    ) { accountId, categoryId, period, query -> Filter(accountId, categoryId, period, query) }
        .flatMapLatest { (accountId, categoryId, period, query) ->
            val dateFrom = period?.first
            val dateTo = period?.second
            when {
                query.length >= MIN_SEARCH_QUERY_LENGTH ->
                    transactionDao.searchTransactions(query.toLikePattern(), accountId, categoryId, dateFrom, dateTo)

                categoryId != null -> transactionDao.selectCategoryTransactions(categoryId, dateFrom, dateTo)

                accountId != null -> transactionDao.selectAccountTransactions(accountId, dateFrom, dateTo)

                else -> transactionDao.selectTransactions(dateFrom, dateTo)
            }
        }

    val state = combine(
        _state,
        accounts,
        categories,
        transactions,
        categoryFilter,
    ) { state, accounts, categories, transactions, filter ->
        state.copy(
            accounts = accounts,
            categories = categories,
            transactions = transactions.filterByCategories(filter, categories),
            filterCategories = filter.categories,
            excludedCategoryIds = filter.excludedCategoryIds,
            categoryFilterAvailable = filter.available,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TransactionsState())

    /**
     * When filter is active, only transactions of the selected categories are kept
     * (transactions without category, e.g. transfers, are hidden).
     * Transactions of child categories are matched by their parent category.
     */
    private fun List<Transaction>.filterByCategories(
        filter: CategoryFilter,
        allCategories: List<Category>,
    ): List<Transaction> {
        val filterActive = filter.available && filter.categories.any { it.id in filter.excludedCategoryIds }
        if (!filterActive) return this

        val selectedIds = filter.categories.map { it.id }.filter { it !in filter.excludedCategoryIds }.toSet()
        val categoriesById = allCategories.associateBy { it.id }
        return filter { transaction ->
            val categoryId = transaction.categoryId ?: return@filter false
            val parentId = categoriesById[categoryId]?.parentCategoryId ?: categoryId
            parentId in selectedIds
        }
    }

    fun onEvent(event: TransactionEvent) {
        when (event) {
            is TransactionEvent.SetAccountId -> {
                sourceAccountId.value = event.accountId
            }

            is TransactionEvent.SetCategoryId -> {
                categoryId.value = event.categoryId
            }

            is TransactionEvent.SetPeriod -> {
                val newPeriod = event.dateFrom to event.dateTo
                period.value = newPeriod
                _state.update { it.copy(period = newPeriod) }
            }

            is TransactionEvent.ClearPeriod -> {
                period.value = null
                _state.update { it.copy(period = null) }
            }

            is TransactionEvent.SetSearchQuery -> {
                _state.update { it.copy(searchQuery = event.query) }
                searchQuery.value = event.query
            }

            is TransactionEvent.ApplyCategoryFilter -> {
                val filterCategoryIds = state.value.filterCategories.map { it.id }.toSet()
                excludedCategoryIds.value = filterCategoryIds - event.selectedCategoryIds
            }

            is TransactionEvent.CloseTransactionContextMenu -> {
                _state.update { it.copy(showingContextMenu = false) }
            }

            is TransactionEvent.OpenTransactionContextMenu -> {
                _state.update { it.copy(showingContextMenu = true, selectedTransaction = event.transaction) }
            }

            is TransactionEvent.RemoveTransaction -> {
                _state.update { it.copy(removingTransaction = true, selectedTransaction = event.transaction) }
            }

            is TransactionEvent.RemoveTransactionCancelled -> {
                _state.update { it.copy(removingTransaction = false, selectedTransaction = null) }
            }

            is TransactionEvent.RemoveTransactionConfirmed -> {
                // Second tap on the confirm button (dialog is not closed yet) would revert the balance twice.
                // _state is checked, not state: state is derived and updated asynchronously.
                if (!_state.value.removingTransaction) return
                _state.update { it.copy(removingTransaction = false, selectedTransaction = null) }

                val transaction = event.transaction
                val sourceAccount = state.value.getAccount(transaction.accountId)

                launchCatching { transactionDao.delete(transaction) }

                when (transaction.type) {
                    TransactionType.INCOME, TransactionType.REFUND, TransactionType.CORRECTION -> {
                        // Debit source account (can be credit for Correction, when amount has sign for correction)
                        val newBalance = sourceAccount.balance
                            .minus(transaction.sourceAmount)
                            .round(2)
                        val updatedAccount = sourceAccount.copy(balance = newBalance)

                        launchCatching { accountDao.update(updatedAccount) }
                    }

                    TransactionType.EXPENSE -> {
                        // Credit source account
                        val sourceAccount = state.value.getAccount(transaction.accountId)
                        val newBalance = sourceAccount.balance
                            .plus(transaction.sourceAmount)
                            .round(2)
                        val updatedAccount = sourceAccount.copy(balance = newBalance)

                        launchCatching { accountDao.update(updatedAccount) }
                    }

                    TransactionType.TRANSFER -> {
                        // Credit source account
                        val sourceAccount = state.value.getAccount(transaction.accountId)
                        val newBalance = sourceAccount.balance
                            .plus(transaction.sourceAmount)
                            .round(2)
                        val updatedAccount = sourceAccount.copy(balance = newBalance)

                        launchCatching { accountDao.update(updatedAccount) }

                        // Debit target account
                        transaction.targetAccountId?.let { targetAccountId ->
                            val targetAccount = state.value.getAccount(targetAccountId)
                            val newBalance = targetAccount.balance
                                .minus((transaction.targetAmount ?: 0.0))
                                .round(2)
                            val updatedTargetAccount = targetAccount.copy(balance = newBalance)

                            launchCatching { accountDao.update(updatedTargetAccount) }
                        }
                    }
                }
            }
        }
    }

    private companion object {
        /** Search starts once user entered more than 2 characters */
        const val MIN_SEARCH_QUERY_LENGTH = 1
        const val SEARCH_DEBOUNCE_MS = 300L

        /** Lowercases query (matched against LOWER() in SQL) and wraps it into a LIKE "contains" pattern, escaping LIKE wildcards ('\' is the ESCAPE char in SQL) */
        fun String.toLikePattern(): String {
            val escaped = lowercase()
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_")
            return "%$escaped%"
        }
    }
}
