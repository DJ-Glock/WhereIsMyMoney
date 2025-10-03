package ru.glockapps.whereismymoney.screens.transactions.add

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
import ru.glockapps.cafemanager.common.models.currency.PriceCurrency.DECIMAL_SEPARATOR
import ru.glockapps.cafemanager.common.models.currency.PriceCurrency.MAX_DECIMAL_LENGTH
import ru.glockapps.whereismymoney.common.ext.round
import ru.glockapps.whereismymoney.R.string as AppText
import ru.glockapps.whereismymoney.common.snackbar.SnackbarManager
import ru.glockapps.whereismymoney.common.snackbar.SnackbarMessage.ResourceSnackbar
import ru.glockapps.whereismymoney.main.WhereIsMyMoneyViewModel
import ru.glockapps.whereismymoney.model.database.AppDatabase
import ru.glockapps.whereismymoney.model.database.entities.Account
import ru.glockapps.whereismymoney.model.database.entities.Transaction
import ru.glockapps.whereismymoney.model.enums.transaction.TransactionType
import javax.inject.Inject

@HiltViewModel
class AddTransactionViewModel @Inject constructor(appDatabase: AppDatabase) : WhereIsMyMoneyViewModel() {
    private val categoryDao = appDatabase.categoryDao()
    private val accountDao = appDatabase.accountDao()
    private val transactionDao = appDatabase.transactionDao()

    private val selectedCategoryId = MutableStateFlow<Int?>(null)
    private val sourceAccountId = MutableStateFlow<Int?>(null)
    private val targetAccountId = MutableStateFlow<Int?>(null)

    private val _state = MutableStateFlow(AddTransactionState())

    @OptIn(ExperimentalCoroutinesApi::class)
    private val _state1 = combine(
        flow = _state,
        flow2 = selectedCategoryId.flatMapLatest {
            it?.let(categoryDao::selectCategoryByIdFlow) ?: flowOf(null)
        },
        flow3 = selectedCategoryId.flatMapLatest {
            it?.let(categoryDao::selectActiveChildCategories) ?: flowOf(null)
        },
        flow4 = sourceAccountId.flatMapLatest {
            it?.let(accountDao::selectAccountByIdFlow) ?: flowOf(null)
        },
        flow5 = targetAccountId.flatMapLatest {
            it?.let(accountDao::selectAccountByIdFlow) ?: flowOf(null)
        }
    ) { state, selectedCategory, childCategories, sourceAccount, targetAccount ->
        state.copy(
            selectedCategory = selectedCategory,
            childCategories = childCategories ?: emptyList(),
            sourceAccount = sourceAccount,
            targetAccount = targetAccount
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AddTransactionState())

    val state = combine(
        flow = _state1,
        flow2 = accountDao.selectActiveAccountsWithGroups(),
        flow3 = categoryDao.selectActiveParentCategories()
    ) { state, accountsWithGroups, parentCategories ->
        state.copy(groupsAndAccounts = accountsWithGroups, parentCategories = parentCategories)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AddTransactionState())

    fun onEvent(event: AddTransactionEvent) {
        when (event) {
            is AddTransactionEvent.SetSelectedCategoryId -> {
                selectedCategoryId.value = event.id
            }

            is AddTransactionEvent.SetSourceAccountId -> {
                sourceAccountId.value = event.id
            }

            is AddTransactionEvent.SetTargetAccountId -> {
                targetAccountId.value = event.id
            }

            AddTransactionEvent.OpenContextMenu -> {
                _state.update { it.copy(showingContextMenu = true) }
            }

            AddTransactionEvent.CloseContextMenu -> {
                _state.update { it.copy(showingContextMenu = false) }
            }

            AddTransactionEvent.SwitchTransactionType -> {
                val currentType = state.value.transactionType
                val newType = when (currentType) {
                    TransactionType.EXPENSE -> TransactionType.INCOME
                    TransactionType.INCOME -> TransactionType.TRANSFER
                    TransactionType.TRANSFER -> TransactionType.REFUND
                    TransactionType.REFUND -> TransactionType.CORRECTION
                    TransactionType.CORRECTION -> TransactionType.EXPENSE
                }

                _state.update { it.copy(transactionType = newType, selectedCategory = null) }
                selectedCategoryId.value = null
            }

            is AddTransactionEvent.SetTransactionType -> {
                _state.update { it.copy(transactionType = event.newType) }
            }

            is AddTransactionEvent.SetSourceAccount -> {
                _state.update { it.copy(sourceAccount = event.account) }
            }

            is AddTransactionEvent.SetTargetAccount -> {
                _state.update { it.copy(targetAccount = event.account) }
            }

            is AddTransactionEvent.SetCategory -> {
                selectedCategoryId.value = event.category.id
                _state.update { it.copy(selectedCategory = event.category) }
            }

            is AddTransactionEvent.SetChildCategory -> {
                _state.update { it.copy(selectedChildCategory = event.category) }
            }

            is AddTransactionEvent.SetNote -> {
                _state.update { it.copy(comment = event.text) }
            }

            is AddTransactionEvent.PressNumericButton -> {
                val buttonValue = event.buttonValue
                val currentValue = state.value.amount
                var newValue = state.value.amount

                if (buttonValue.toIntOrNull() != null) {
                    if (!currentValue.contains(DECIMAL_SEPARATOR)) {
                        newValue += buttonValue
                    } else if ((currentValue.substring(
                            currentValue.indexOf(DECIMAL_SEPARATOR),
                            currentValue.length
                        ).length) <= MAX_DECIMAL_LENGTH
                    ) {
                        newValue += buttonValue
                    }
                } else if (buttonValue == DECIMAL_SEPARATOR && !currentValue.contains(DECIMAL_SEPARATOR)) {
                    newValue += buttonValue
                }

                _state.update { it.copy(amount = newValue) }
            }

            AddTransactionEvent.PressNegativeButton -> {
                val currentState = state.value.amount
                var newState: String

                if (currentState.contains("-")) {
                    newState = currentState.replace("-", "")
                } else {
                    newState = "-$currentState"
                }

                _state.update { it.copy(amount = newState) }
            }

            AddTransactionEvent.PressDecimalSeparatorButton -> {
                val currentValue = state.value.amount
                if (!currentValue.contains(DECIMAL_SEPARATOR)) {
                    val newValue = currentValue + DECIMAL_SEPARATOR

                    _state.update { it.copy(amount = newValue) }
                }
            }

            AddTransactionEvent.PressBackspaceButton -> {
                val newValue = state.value.amount.dropLast(1)
                _state.update { it.copy(amount = newValue) }
            }

            AddTransactionEvent.OpenCloseTimePicker -> {
                // TODO: show DateTimePicker
            }

            is AddTransactionEvent.SaveTransaction -> {
                if (state.value.sourceAccount == null) {
                    SnackbarManager.showMessage(
                        ResourceSnackbar(AppText.select_correct_account),
                    )
                } else if (state.value.amount.isEmpty()) {
                    SnackbarManager.showMessage(
                        ResourceSnackbar(AppText.enter_correct_amount),
                    )
                } else if (state.value.transactionType == TransactionType.TRANSFER && state.value.targetAccount == null) {
                    SnackbarManager.showMessage(
                        ResourceSnackbar(AppText.select_correct_target_account),
                    )
                } else if ((state.value.transactionType == TransactionType.INCOME ||
                        state.value.transactionType == TransactionType.EXPENSE ||
                        state.value.transactionType == TransactionType.REFUND) &&
                    !(state.value.selectedChildCategory != null || state.value.selectedCategory != null)
                ) {
                    SnackbarManager.showMessage(
                        ResourceSnackbar(AppText.select_correct_category),
                    )
                } else {
                    state.value.sourceAccount?.let { sourceAccount ->
                        var transaction = Transaction()
                        val amount = state.value.amount.replace(",",".").toDouble().round(2)

                        when (state.value.transactionType) {
                            TransactionType.INCOME, TransactionType.EXPENSE, TransactionType.REFUND -> {
                                val categoryId = state.value.selectedChildCategory?.id ?: state.value.selectedCategory!!.id
                                transaction = transaction.copy(
                                    accountId = sourceAccount.id,
                                    categoryId = categoryId,
                                    type = state.value.transactionType,
                                    sourceAmount = amount,
                                    sourceCurrency = sourceAccount.currency,
                                    comment = state.value.comment
                                )
                            }

                            TransactionType.TRANSFER -> {
                                transaction = transaction.copy(
                                    accountId = sourceAccount.id,
                                    targetAccountId = state.value.targetAccount!!.id,
                                    type = state.value.transactionType,
                                    sourceAmount = amount,
                                    sourceCurrency = sourceAccount.currency,
                                    targetAmount = amount,
                                    targetCurrency = state.value.targetAccount!!.currency,
                                    comment = state.value.comment
                                )
                            }
                            TransactionType.CORRECTION -> {
                                val oldBalance = sourceAccount.balance
                                val newBalance = amount
                                val delta = newBalance - oldBalance

                                transaction = transaction.copy(
                                    accountId = sourceAccount.id,
                                    type = state.value.transactionType,
                                    sourceAmount = delta,
                                    sourceCurrency = sourceAccount.currency,
                                    comment = state.value.comment
                                )
                            }
                        }

                        launchCatching { transactionDao.insert(transaction) }

                        var newSourceAccount: Account
                        when (state.value.transactionType) {
                            TransactionType.INCOME, TransactionType.REFUND -> {
                                val newBalance = (sourceAccount.balance + amount).round(2)
                                newSourceAccount = sourceAccount.copy(balance = newBalance)
                            }
                            TransactionType.CORRECTION -> {
                                newSourceAccount = sourceAccount.copy(balance = amount)
                            }
                            else -> {
                                val newBalance = (sourceAccount.balance - amount).round(2)
                                newSourceAccount = sourceAccount.copy(balance = newBalance)
                            }
                        }

                        launchCatching { accountDao.update(newSourceAccount) }

                        if (state.value.targetAccount != null && state.value.transactionType == TransactionType.TRANSFER) {
                            val newBalance = (state.value.targetAccount!!.balance + amount).round(2)
                            val newTargetAccount = state.value.targetAccount!!.copy(balance = newBalance.round(2))

                            launchCatching { accountDao.update(newTargetAccount) }
                        }
                    }

                    event.navigateUp()
                }
            }

            AddTransactionEvent.OpenSourceAccountPopup -> {
                _state.update { it.copy(choosingSourceAccount = true) }
            }

            AddTransactionEvent.OpenTargetAccountPopup -> {
                _state.update { it.copy(choosingTargetAccount = true) }
            }

            AddTransactionEvent.CloseAccountsPopup -> {
                _state.update { it.copy(choosingSourceAccount = false, choosingTargetAccount = false) }
            }

            AddTransactionEvent.OpenCategoriesPopup -> {
                _state.update { it.copy(showingCategoriesPopup = true) }
            }

            AddTransactionEvent.CloseCategoriesPopup -> {
                _state.update { it.copy(showingCategoriesPopup = false) }
            }
        }
    }
}
