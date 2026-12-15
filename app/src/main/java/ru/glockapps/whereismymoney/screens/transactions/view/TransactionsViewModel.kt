package ru.glockapps.whereismymoney.screens.transactions.view

import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import ru.glockapps.whereismymoney.common.ext.isPositive
import ru.glockapps.whereismymoney.main.WhereIsMyMoneyViewModel
import ru.glockapps.whereismymoney.model.database.AppDatabase
import ru.glockapps.whereismymoney.model.database.dao.applyToBalances
import ru.glockapps.whereismymoney.model.database.entities.Account
import ru.glockapps.whereismymoney.model.database.entities.Category
import ru.glockapps.whereismymoney.model.database.entities.Transaction
import ru.glockapps.whereismymoney.model.database.entities.sortedAccounts
import ru.glockapps.whereismymoney.model.enums.category.CategoryType
import ru.glockapps.whereismymoney.model.enums.transaction.TransactionType
import java.math.BigDecimal
import java.time.LocalDate
import javax.inject.Inject

@HiltViewModel
class TransactionsViewModel @Inject constructor(private val appDatabase: AppDatabase) :
    WhereIsMyMoneyViewModel(appDatabase) {

    private val accountDao = appDatabase.accountDao()
    private val categoryDao = appDatabase.categoryDao()
    private val transactionDao = appDatabase.transactionDao()
    private var initialized = false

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

    /** Accounts user deselected in the filter. Empty = all transactions are shown. */
    private val excludedAccountIds = MutableStateFlow<Set<Int>>(emptySet())

    private data class AccountFilter(
        val accounts: List<Account>,
        val excludedAccountIds: Set<Int>,
        val available: Boolean,
    )

    private val filterAccounts = accountDao.selectActiveAccountsWithGroups().map { it.sortedAccounts() }

    private val accountFilter = combine(
        filterAccounts,
        excludedAccountIds,
        sourceAccountId,
    ) { accounts, excluded, accountId -> AccountFilter(accounts, excluded, available = accountId == null) }

    /** Accounts left in the filter, null = filter is off. Accounts missing in the filter (archived) are not shown */
    private val selectedAccountIds = combine(filterAccounts, excludedAccountIds) { accounts, excluded ->
        if (excluded.isEmpty()) null else accounts.map { it.id }.filter { it !in excluded }
    }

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
        val selectedAccountIds: List<Int>?,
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
        selectedAccountIds,
    ) { accountId, categoryId, period, query, selected -> Filter(accountId, categoryId, period, query, selected) }
        .flatMapLatest { (accountId, categoryId, period, query, selectedAccountIds) ->
            val dateFrom = period?.first
            val dateTo = period?.second
            // Screen of a single account has no account filter
            val accountIds = selectedAccountIds.takeIf { accountId == null }
            val filterByAccounts = accountIds != null
            when {
                query.length >= MIN_SEARCH_QUERY_LENGTH -> transactionDao.searchTransactions(
                    query.toLikePattern(),
                    accountId,
                    categoryId,
                    dateFrom,
                    dateTo,
                    filterByAccounts,
                    accountIds.orEmpty(),
                )

                categoryId != null -> transactionDao.selectCategoryTransactions(
                    categoryId,
                    dateFrom,
                    dateTo,
                    filterByAccounts,
                    accountIds.orEmpty(),
                )

                accountId != null -> transactionDao.selectAccountTransactions(accountId, dateFrom, dateTo)

                else -> transactionDao.selectTransactions(dateFrom, dateTo, filterByAccounts, accountIds.orEmpty())
            }
        }

    val state = combine(
        _state,
        accounts,
        categories,
        transactions,
        combine(categoryFilter, accountFilter, ::Pair),
    ) { state, accounts, categories, transactions, (filter, accountFilter) ->
        state.copy(
            accounts = accounts,
            categories = categories,
            transactions = transactions.filterByCategories(filter, categories),
            filterCategories = filter.categories,
            excludedCategoryIds = filter.excludedCategoryIds,
            categoryFilterAvailable = filter.available,
            filterAccounts = accountFilter.accounts,
            excludedAccountIds = accountFilter.excludedAccountIds,
            accountFilterAvailable = accountFilter.available,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TransactionsState())

    internal fun stateWithSubcategoryBreakdown(parentId: Int) = combine(
        state,
        appDatabase.settingsDao().selectSettings(),
        appDatabase.fxRateDao().getLatestFxRates(),
    ) { state, settings, rates ->
        val parent = state.categories.firstOrNull { it.id == parentId } ?: return@combine state
        val children = state.categories.filter { it.parentCategoryId == parentId }.associateBy { it.id }
        if (children.isEmpty()) return@combine state
        val visibleAccountIds = state.accounts.filterNot { it.hidden }.map { it.id }.toSet()
        val currency = settings.defaultCurrency
        val ratesToDefault = rates.filter { it.targetCcy == currency }.associateBy { it.baseCcy }
        val amounts = mutableMapOf<Category, BigDecimal>()

        for (transaction in state.transactions) {
            val child = children[transaction.categoryId] ?: continue
            if (transaction.accountId !in visibleAccountIds) continue

            val rate = if (transaction.sourceCurrency == currency) {
                BigDecimal.ONE
            } else {
                ratesToDefault[transaction.sourceCurrency]?.rate ?: continue
            }
            val amount = transaction.sourceAmount * rate
            val signedAmount = if (transaction.type == TransactionType.REFUND) -amount else amount
            amounts[child] = amounts.getOrDefault(child, BigDecimal.ZERO) + signedAmount
        }

        val positiveAmounts = amounts.toList().filter { it.second.isPositive() }.sortedByDescending { it.second }
        state.copy(subcategoryBreakdown = SubcategoryBreakdown(parent, positiveAmounts, currency))
    }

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

    internal fun initialize(
        accountId: Int?,
        categoryId: Int?,
        dateFrom: LocalDate?,
        dateTo: LocalDate?,
        accountIds: Set<Int>,
    ) {
        // The same ViewModel can outlive the destination's composition.
        if (initialized) return
        initialized = true

        categoryId?.let { onEvent(TransactionEvent.SetCategoryId(it)) }
        accountId?.let { onEvent(TransactionEvent.SetAccountId(it)) }
        if (dateFrom != null && dateTo != null) onEvent(TransactionEvent.SetPeriod(dateFrom, dateTo))
        if (accountIds.isNotEmpty()) onEvent(TransactionEvent.SetSelectedAccounts(accountIds))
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

            is TransactionEvent.SetSelectedAccounts -> launchCatching {
                val filterAccountIds = filterAccounts.first().map { it.id }.toSet()
                excludedAccountIds.value = filterAccountIds - event.accountIds
            }

            is TransactionEvent.ClearPeriod -> {
                period.value = null
                _state.update { it.copy(period = null) }
            }

            is TransactionEvent.SetSearchQuery -> {
                _state.update { it.copy(searchQuery = event.query) }
                searchQuery.value = event.query
            }

            is TransactionEvent.ApplyFilter -> {
                val filterCategoryIds = state.value.filterCategories.map { it.id }.toSet()
                excludedCategoryIds.value = filterCategoryIds - event.selectedCategoryIds
                event.selectedAccountIds?.let { selected ->
                    excludedAccountIds.value = state.value.filterAccounts.map { it.id }.toSet() - selected
                }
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

                launchCatching {
                    appDatabase.withTransaction {
                        transactionDao.delete(transaction)
                        accountDao.applyToBalances(transaction, sign = -1)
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
