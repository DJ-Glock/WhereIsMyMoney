package ru.glockapps.whereismymoney.screens.transactions.view

import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import ru.glockapps.whereismymoney.common.ext.round
import ru.glockapps.whereismymoney.main.WhereIsMyMoneyViewModel
import ru.glockapps.whereismymoney.model.database.AppDatabase
import ru.glockapps.whereismymoney.model.enums.transaction.TransactionType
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

    private val _state = MutableStateFlow(TransactionsState())

    @OptIn(ExperimentalCoroutinesApi::class)
    val state = combine(
        flow = _state,
        flow2 = accounts,
        flow3 = categories,
        flow4 = categoryId.flatMapLatest {
            it?.let(transactionDao::selectCategoryTransactions) ?: flowOf(emptyList())
        },
        flow5 = sourceAccountId.flatMapLatest {
            it?.let(transactionDao::selectAccountTransactions) ?: transactionDao.selectAllTransactions()
        }
    ) { state, accounts, categories, categoryTransactions, allTransactions ->
        val transactions = when {
            categoryId.value != null -> categoryTransactions
            else -> allTransactions
        }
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
}
