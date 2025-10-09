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
import ru.glockapps.whereismymoney.common.ext.toMyDouble
import ru.glockapps.whereismymoney.R.string as AppText
import ru.glockapps.whereismymoney.common.snackbar.SnackbarManager
import ru.glockapps.whereismymoney.common.snackbar.SnackbarMessage.ResourceSnackbar
import ru.glockapps.whereismymoney.main.WhereIsMyMoneyViewModel
import ru.glockapps.whereismymoney.model.database.AppDatabase
import ru.glockapps.whereismymoney.model.database.entities.Account
import ru.glockapps.whereismymoney.model.database.entities.Transaction
import ru.glockapps.whereismymoney.model.defaults.Constants.DIVIDE_SYMBOL
import ru.glockapps.whereismymoney.model.defaults.Constants.MINUS_SYMBOL
import ru.glockapps.whereismymoney.model.defaults.Constants.MULTIPLY_SYMBOL
import ru.glockapps.whereismymoney.model.defaults.Constants.PLUS_SYMBOL
import ru.glockapps.whereismymoney.model.enums.transaction.TransactionType
import javax.inject.Inject
import kotlin.math.abs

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

                _state.update {
                    it.copy(
                        transactionType = newType,
                        selectedCategory = null,
                        enteringTargetAmount = false,
                        targetAmount = ""
                    )
                }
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

            is AddTransactionEvent.SelectAmount -> {
                _state.update { it.copy(enteringTargetAmount = false) }
            }

            is AddTransactionEvent.SelectTargetAmount -> {
                _state.update { it.copy(enteringTargetAmount = true) }
            }

            is AddTransactionEvent.PressNumericButton -> {
                val buttonValue = event.buttonValue
                val value = if (state.value.enteringTargetAmount) state.value.targetAmount else state.value.amount
                var newValue = value

                if (buttonValue.toIntOrNull() != null) {
                    if (!value.contains(DECIMAL_SEPARATOR)) {
                        if (value.isEmpty() || value == "0") {
                            newValue = buttonValue
                        } else {
                            newValue += buttonValue
                        }
                    } else if ((value.substring(
                            value.indexOf(DECIMAL_SEPARATOR),
                            value.length
                        ).length) <= MAX_DECIMAL_LENGTH
                    ) {
                        newValue += buttonValue
                    }
                } else if (buttonValue == DECIMAL_SEPARATOR && !value.contains(DECIMAL_SEPARATOR)) {
                    newValue += buttonValue
                }

                if (state.value.enteringTargetAmount) {
                    _state.update { it.copy(targetAmount = newValue) }
                } else {
                    _state.update { it.copy(amount = newValue) }
                }
            }

            AddTransactionEvent.PressNegativeButton -> {
                val value = if (state.value.enteringTargetAmount) state.value.targetAmount else state.value.amount
                val newValue = if (value.contains("-")) {
                    value.replace("-", "")
                } else {
                    "-$value"
                }

                if (state.value.enteringTargetAmount) {
                    _state.update { it.copy(targetAmount = newValue) }
                } else {
                    _state.update { it.copy(amount = newValue) }
                }
            }

            AddTransactionEvent.PressDecimalSeparatorButton -> {
                val value = if (state.value.enteringTargetAmount) state.value.targetAmount else state.value.amount
                var newValue = value

                if (!value.contains(DECIMAL_SEPARATOR)) {
                    newValue += DECIMAL_SEPARATOR
                }

                if (state.value.enteringTargetAmount) {
                    _state.update { it.copy(targetAmount = newValue) }
                } else {
                    _state.update { it.copy(amount = newValue) }
                }
            }

            AddTransactionEvent.PressBackspaceButton -> {
                if (state.value.enteringTargetAmount) {
                    val newValue = state.value.targetAmount.dropLast(1)
                    _state.update { it.copy(targetAmount = newValue) }
                } else {
                    val newValue = state.value.amount.dropLast(1)
                    _state.update { it.copy(amount = newValue) }
                }
            }

            AddTransactionEvent.PressPlusButton -> {
                if (state.value.calcOperand.isEmpty() || state.value.calcOperand.isEmpty()) {
                    _state.update {
                        it.copy(
                            amount = "",
                            calcOperand = state.value.amount,
                            calcOperation = PLUS_SYMBOL
                        )
                    }
                } else {
                    calculateAmount()
                }
            }

            AddTransactionEvent.PressMinusButton -> {
                if (state.value.calcOperand.isEmpty() || state.value.calcOperand.isEmpty()) {
                    _state.update {
                        it.copy(
                            amount = "",
                            calcOperand = state.value.amount,
                            calcOperation = MINUS_SYMBOL
                        )
                    }
                } else {
                    calculateAmount()
                }
            }

            AddTransactionEvent.PressMultiplyButton -> {
                if (state.value.calcOperand.isEmpty() || state.value.calcOperand.isEmpty()) {
                    _state.update {
                        it.copy(
                            amount = "",
                            calcOperand = state.value.amount,
                            calcOperation = MULTIPLY_SYMBOL
                        )
                    }
                } else {
                    calculateAmount()
                }
            }

            AddTransactionEvent.PressDivideButton -> {
                if (state.value.calcOperand.isEmpty() || state.value.calcOperand.isEmpty()) {
                    _state.update {
                        it.copy(
                            amount = "",
                            calcOperand = state.value.amount,
                            calcOperation = DIVIDE_SYMBOL
                        )
                    }
                } else {
                    calculateAmount()
                }
            }

            AddTransactionEvent.PressEqualsButton -> {
                calculateAmount()
            }

            AddTransactionEvent.ResetCalculator -> {
                _state.update { it.copy(amount = "", calcOperand = "", calcOperation = "") }
            }

            is AddTransactionEvent.SaveTransaction -> {
                if (state.value.sourceAccount == null) {
                    SnackbarManager.showMessage(
                        ResourceSnackbar(AppText.select_correct_account),
                    )
                } else if (state.value.amount.isEmpty() || state.value.enteringTargetAmount && state.value.targetAmount.isEmpty()) {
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
                        val amount = state.value.amount.replace(",", ".").toMyDouble().round(2)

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

                        when (state.value.transactionType) {
                            TransactionType.INCOME, TransactionType.EXPENSE, TransactionType.REFUND -> {
                                val categoryId =
                                    state.value.selectedChildCategory?.id ?: state.value.selectedCategory!!.id
                                transaction = transaction.copy(
                                    accountId = sourceAccount.id,
                                    categoryId = categoryId,
                                    type = state.value.transactionType,
                                    sourceAmount = abs(amount),
                                    sourceCurrency = sourceAccount.currency,
                                    comment = state.value.comment,
                                    creationTime = state.value.dateTime,
                                    creationDate = state.value.dateTime.toLocalDate()
                                )
                            }

                            TransactionType.TRANSFER -> {
                                state.value.targetAccount?.let { targetAccount ->
                                    val targetAmount = when (sourceAccount.currency == targetAccount.currency) {
                                        true -> amount
                                        false -> state.value.targetAmount.toMyDouble()
                                    }

                                    transaction = transaction.copy(
                                        accountId = sourceAccount.id,
                                        targetAccountId = targetAccount.id,
                                        type = state.value.transactionType,
                                        sourceAmount = abs(amount),
                                        sourceCurrency = sourceAccount.currency,
                                        targetAmount = abs(targetAmount),
                                        targetCurrency = targetAccount.currency,
                                        comment = state.value.comment,
                                        creationTime = state.value.dateTime,
                                        creationDate = state.value.dateTime.toLocalDate()
                                    )

                                    val newBalance = (targetAccount.balance + targetAmount).round(2)
                                    val newTargetAccount = targetAccount.copy(balance = newBalance.round(2))

                                    launchCatching { accountDao.update(newTargetAccount) }
                                }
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
                                    comment = state.value.comment,
                                    creationTime = state.value.dateTime,
                                    creationDate = state.value.dateTime.toLocalDate()
                                )
                            }
                        }

                        launchCatching { transactionDao.insert(transaction) }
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

            AddTransactionEvent.OpenDatePicker -> {
                _state.update { it.copy(showingDatePicker = true) }
            }

            AddTransactionEvent.CloseDatePicker -> {
                _state.update { it.copy(showingDatePicker = false) }
            }

            is AddTransactionEvent.SetDateTime -> {
                _state.update { it.copy(dateTime = event.date) }
            }
        }
    }

    private fun calculateAmount() {
        if ((state.value.calcOperation.isEmpty() || state.value.calcOperand.isEmpty() || state.value.amount.isEmpty())
        ) {
            return
        } else if (state.value.calcOperation == DIVIDE_SYMBOL && state.value.amount.toMyDouble() == 0.0
        ) {
            return
        }

        val firstOperand = state.value.calcOperand.toMyDouble()
        val secondOperand = state.value.amount.toMyDouble()
        var result = 0.0

        when (state.value.calcOperation) {
            PLUS_SYMBOL -> {
                result = firstOperand + secondOperand
            }

            MINUS_SYMBOL -> {
                result = firstOperand - secondOperand
            }

            MULTIPLY_SYMBOL -> {
                result = firstOperand * secondOperand
            }

            DIVIDE_SYMBOL -> {
                result = firstOperand / secondOperand
            }

            else -> {}
        }

        _state.update { it.copy(amount = result.toString(), calcOperand = "", calcOperation = "") }
    }
}
