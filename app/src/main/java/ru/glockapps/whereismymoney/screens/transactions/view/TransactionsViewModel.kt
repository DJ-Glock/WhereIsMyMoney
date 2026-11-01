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
    /** Optional date range (inclusive): first = date from, second = date to */
    private val period = MutableStateFlow<Pair<LocalDate, LocalDate>?>(null)

    private val searchQuery = MutableStateFlow("")

    private val _state = MutableStateFlow(TransactionsState())

    private data class Filter(
        val accountId: Int?,
        val categoryId: Int?,
        val period: Pair<LocalDate, LocalDate>?,
        val query: String,
    )

    /**
     * Single source of transactions for the screen. When the search query is long enough,
     * the SQL search is used (scoped to the account/category/period filter, if any);
     * otherwise falls back to the regular category/account/all queries.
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

                categoryId != null && dateFrom != null && dateTo != null ->
                    transactionDao.selectCategoryTransactionsForPeriod(categoryId, dateFrom, dateTo)

                categoryId != null -> transactionDao.selectCategoryTransactions(categoryId)

                accountId != null -> transactionDao.selectAccountTransactions(accountId)

                else -> transactionDao.selectAllTransactions()
            }
        }

    val state = combine(_state, accounts, categories, transactions) { state, accounts, categories, transactions ->
        state.copy(accounts = accounts, categories = categories, transactions = transactions)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TransactionsState())

    fun onEvent(event: TransactionEvent) {
        when (event) {
            is TransactionEvent.SetAccountId -> {
                sourceAccountId.value = event.accountId
            }

            is TransactionEvent.SetCategoryId -> {
                categoryId.value = event.categoryId
            }

            is TransactionEvent.SetPeriod -> {
                period.value = event.dateFrom to event.dateTo
            }

            is TransactionEvent.SetSearchQuery -> {
                _state.update { it.copy(searchQuery = event.query) }
                searchQuery.value = event.query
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
