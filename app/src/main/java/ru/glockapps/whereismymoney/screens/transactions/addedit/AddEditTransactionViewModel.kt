package ru.glockapps.whereismymoney.screens.transactions.addedit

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
import ru.glockapps.whereismymoney.common.ext.getNextWorkingDate
import ru.glockapps.whereismymoney.common.ext.getPreviousWorkingDate
import ru.glockapps.whereismymoney.common.ext.isWeekend
import ru.glockapps.whereismymoney.common.ext.round
import ru.glockapps.whereismymoney.common.ext.toMyDouble
import ru.glockapps.whereismymoney.common.models.currency.PriceFormatter.DECIMAL_SEPARATOR
import ru.glockapps.whereismymoney.common.models.currency.PriceFormatter.MAX_DECIMAL_LENGTH
import ru.glockapps.whereismymoney.common.snackbar.SnackbarManager
import ru.glockapps.whereismymoney.common.snackbar.SnackbarMessage.ResourceSnackbar
import ru.glockapps.whereismymoney.main.WhereIsMyMoneyViewModel
import ru.glockapps.whereismymoney.model.database.AppDatabase
import ru.glockapps.whereismymoney.model.database.entities.Account
import ru.glockapps.whereismymoney.model.database.entities.ScheduledTransaction
import ru.glockapps.whereismymoney.model.database.entities.Settings
import ru.glockapps.whereismymoney.model.database.entities.Transaction
import ru.glockapps.whereismymoney.model.defaults.Constants.DIVIDE_SYMBOL
import ru.glockapps.whereismymoney.model.defaults.Constants.MINUS_SYMBOL
import ru.glockapps.whereismymoney.model.defaults.Constants.MULTIPLY_SYMBOL
import ru.glockapps.whereismymoney.model.defaults.Constants.PLUS_SYMBOL
import ru.glockapps.whereismymoney.model.enums.transaction.HolidayStrategy
import ru.glockapps.whereismymoney.model.enums.transaction.TransactionType
import javax.inject.Inject
import kotlin.math.abs
import ru.glockapps.whereismymoney.R.string as AppText

@HiltViewModel
class AddEditTransactionViewModel @Inject constructor(appDatabase: AppDatabase) : WhereIsMyMoneyViewModel(appDatabase) {
    private val categoryDao = appDatabase.categoryDao()
    private val accountDao = appDatabase.accountDao()
    private val fxRateDao = appDatabase.fxRateDao()
    private val transactionDao = appDatabase.transactionDao()
    private val scheduledTransactionDao = appDatabase.scheduledTransactionDao()
    private val settingsDao = appDatabase.settingsDao()

    private val parentCategoryId = MutableStateFlow<Int?>(null)
    private val sourceAccountId = MutableStateFlow<Int?>(null)
    private val targetAccountId = MutableStateFlow<Int?>(null)
    private val _state = MutableStateFlow(AddEditTransactionState())

    /** Screen closes after a successful save, repeated taps (double tap on a slow device) must not save again */
    private var saved = false

    @OptIn(ExperimentalCoroutinesApi::class)
    private val _state1 = combine(
        flow = _state,
        flow2 = parentCategoryId.flatMapLatest {
            it?.let(categoryDao::selectCategoryById) ?: flowOf(null)
        },
        flow3 = parentCategoryId.flatMapLatest {
            it?.let(categoryDao::selectActiveChildCategories) ?: flowOf(null)
        },
        flow4 = settingsDao.selectSettings()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), Settings()),
        flow5 = fxRateDao.getLatestFxRates()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()),
    ) { state, parentCategory, childCategories, settings, fxRates ->
        state.copy(
            parentCategory = parentCategory,
            childCategories = childCategories?.sortedBy { it.position } ?: emptyList(),
            settings = settings,
            fxRates = fxRates
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AddEditTransactionState())

    @OptIn(ExperimentalCoroutinesApi::class)
    val state = combine(
        flow = _state1,
        flow2 = accountDao.selectActiveAccountsWithGroups(),
        flow3 = categoryDao.selectActiveParentCategories(),
        flow4 = sourceAccountId.flatMapLatest {
            it?.let(accountDao::selectAccountById) ?: flowOf(null)
        },
        flow5 = targetAccountId.flatMapLatest {
            it?.let(accountDao::selectAccountById) ?: flowOf(null)
        }
    ) { state, accountsWithGroups, parentCategories, sourceAccount, targetAccount ->
        state.copy(
            groupsAndAccounts = accountsWithGroups,
            parentCategories = parentCategories,
            sourceAccount = sourceAccount,
            targetAccount = targetAccount
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AddEditTransactionState())

    /** Selects the category of an existing transaction: its parent category and, if it is a child one, itself */
    private suspend fun selectCategory(transactionCategoryId: Int) {
        val parentCategory = categoryDao.selectParentCategoryOrSelfByIdOnce(transactionCategoryId)
        parentCategoryId.value = parentCategory.id

        if (transactionCategoryId != parentCategory.id) {
            val childCategory = categoryDao.selectCategoryByIdOnce(transactionCategoryId)
            _state.update { it.copy(childCategory = childCategory) }
        }
    }

    fun onEvent(event: AddEditTransactionEvent) {
        when (event) {
            is AddEditTransactionEvent.SetEditedTransactionId -> {
                launchCatching {
                    val transaction = transactionDao.selectTransactionByIdOnce(event.id)
                    sourceAccountId.value = transaction.accountId
                    targetAccountId.value = transaction.targetAccountId

                    _state.update {
                        it.copy(
                            transactionType = transaction.type,
                            editedTransaction = transaction,
                            amount = transaction.sourceAmount.toString(),
                            targetAmount = transaction.targetAmount?.toString() ?: "",
                            comment = transaction.comment,
                            dateTime = transaction.creationTime
                        )
                    }

                    transaction.categoryId?.let { selectCategory(it) }
                }
            }

            is AddEditTransactionEvent.SetRefundedTransactionId -> {
                launchCatching {
                    // A new transaction (nothing is edited): only amount, account, category and comment are taken over.
                    // Currency comes from the account, so the original account is preselected (user can change it).
                    val expense = transactionDao.selectTransactionByIdOnce(event.id)
                    sourceAccountId.value = expense.accountId

                    _state.update {
                        it.copy(
                            transactionType = TransactionType.REFUND,
                            amount = expense.sourceAmount.toString(),
                            comment = expense.comment,
                        )
                    }

                    expense.categoryId?.let { selectCategory(it) }
                }
            }

            is AddEditTransactionEvent.SetEditedScheduledTransactionId -> {
                launchCatching {
                    val transaction = scheduledTransactionDao.selectTransactionByIdOnce(event.id)
                    sourceAccountId.value = transaction.accountId
                    targetAccountId.value = transaction.targetAccountId

                    _state.update {
                        it.copy(
                            transactionType = transaction.type,
                            editedScheduledTransaction = transaction,
                            amount = transaction.sourceAmount.toString(),
                            targetAmount = transaction.targetAmount?.toString() ?: "",
                            comment = transaction.comment,
                            plannedDate = transaction.plannedNextDate,
                            repeatCount = transaction.count.toString(),
                            intervalCount = transaction.interval.toString(),
                            intervalType = transaction.intervalType,
                            holidayStrategy = transaction.holidayStrategy,
                            scheduledTransaction = true,
                        )
                    }

                    transaction.categoryId?.let { selectCategory(it) }
                }
            }

            is AddEditTransactionEvent.SetParentCategoryId -> {
                parentCategoryId.value = event.id
                _state.update { it.copy(childCategory = null) }
            }

            is AddEditTransactionEvent.SetSourceAccountId -> {
                switchActiveAmount(target = false)
                sourceAccountId.value = event.id
            }

            is AddEditTransactionEvent.SetTargetAccountId -> {
                switchActiveAmount(target = false)
                targetAccountId.value = event.id
            }

            AddEditTransactionEvent.OpenContextMenu -> {
                _state.update { it.copy(showingContextMenu = true) }
            }

            AddEditTransactionEvent.CloseContextMenu -> {
                _state.update { it.copy(showingContextMenu = false) }
            }

            AddEditTransactionEvent.SwitchEditTransactionType -> {
                val currentType = state.value.transactionType
                val newType = when (state.value.scheduledTransaction) {
                    true -> when (currentType) {
                        TransactionType.EXPENSE -> TransactionType.INCOME
                        TransactionType.INCOME -> TransactionType.TRANSFER
                        TransactionType.TRANSFER -> TransactionType.EXPENSE
                        else -> TransactionType.EXPENSE
                    }

                    false -> when (currentType) {
                        TransactionType.EXPENSE -> TransactionType.INCOME
                        TransactionType.INCOME -> TransactionType.TRANSFER
                        TransactionType.TRANSFER -> TransactionType.REFUND
                        TransactionType.REFUND -> TransactionType.CORRECTION
                        TransactionType.CORRECTION -> TransactionType.EXPENSE
                    }
                }

                switchActiveAmount(target = false)
                _state.update {
                    it.copy(
                        transactionType = newType,
                        parentCategory = null,
                        childCategory = null,
                        targetAmount = ""
                    )
                }
                parentCategoryId.value = null
            }

            is AddEditTransactionEvent.SetEditTransactionType -> {
                switchActiveAmount(target = false)
                _state.update { it.copy(transactionType = event.newType, targetAmount = "") }
            }

            is AddEditTransactionEvent.SetSourceAccount -> {
                _state.update { it.copy(sourceAccount = event.account) }
            }

            is AddEditTransactionEvent.SetTargetAccount -> {
                _state.update { it.copy(targetAccount = event.account) }
            }

            is AddEditTransactionEvent.SetChildCategory -> {
                _state.update { it.copy(childCategory = event.category) }
            }

            is AddEditTransactionEvent.SetNote -> {
                _state.update { it.copy(comment = event.text) }
            }

            is AddEditTransactionEvent.SelectAmount -> switchActiveAmount(target = false)

            is AddEditTransactionEvent.SelectTargetAmount -> switchActiveAmount(target = true)

            is AddEditTransactionEvent.PressNumericButton -> {
                val buttonValue = event.buttonValue
                val value = if (_state.value.enteringTargetAmount) _state.value.targetAmount else _state.value.amount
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

                if (_state.value.enteringTargetAmount) {
                    _state.update { it.copy(targetAmount = newValue) }
                } else {
                    _state.update { it.copy(amount = newValue) }
                }
            }

            AddEditTransactionEvent.PressNegativeButton -> {
                val value = if (_state.value.enteringTargetAmount) _state.value.targetAmount else _state.value.amount
                val newValue = if (value.contains("-")) {
                    value.replace("-", "")
                } else {
                    "-$value"
                }

                if (_state.value.enteringTargetAmount) {
                    _state.update { it.copy(targetAmount = newValue) }
                } else {
                    _state.update { it.copy(amount = newValue) }
                }
            }

            AddEditTransactionEvent.PressDecimalSeparatorButton -> {
                val value = if (_state.value.enteringTargetAmount) _state.value.targetAmount else _state.value.amount
                var newValue = value

                if (!value.contains(DECIMAL_SEPARATOR)) {
                    newValue += DECIMAL_SEPARATOR
                }

                if (_state.value.enteringTargetAmount) {
                    _state.update { it.copy(targetAmount = newValue) }
                } else {
                    _state.update { it.copy(amount = newValue) }
                }
            }

            AddEditTransactionEvent.PressBackspaceButton -> {
                if (_state.value.enteringTargetAmount) {
                    val newValue = _state.value.targetAmount.dropLast(1)
                    _state.update { it.copy(targetAmount = newValue) }
                } else {
                    val newValue = _state.value.amount.dropLast(1)
                    _state.update { it.copy(amount = newValue) }
                }
            }

            AddEditTransactionEvent.PressPlusButton -> {
                calculatorOperation(PLUS_SYMBOL)
            }

            AddEditTransactionEvent.PressMinusButton -> {
                calculatorOperation(MINUS_SYMBOL)
            }

            AddEditTransactionEvent.PressMultiplyButton -> {
                calculatorOperation(MULTIPLY_SYMBOL)
            }

            AddEditTransactionEvent.PressDivideButton -> {
                calculatorOperation(DIVIDE_SYMBOL)
            }

            AddEditTransactionEvent.PressEqualsButton -> {
                calculateAmount()
            }

            AddEditTransactionEvent.ResetCalculator -> {
                if (_state.value.enteringTargetAmount) {
                    _state.update { it.copy(targetAmount = "", calcOperand = "", calcOperation = "") }
                } else {
                    _state.update { it.copy(amount = "", calcOperand = "", calcOperation = "") }
                }
            }

            AddEditTransactionEvent.SwitchSchedulingTransaction -> {
                val newState = _state.value.scheduledTransaction.not()
                _state.update { it.copy(scheduledTransaction = newState) }
            }

            is AddEditTransactionEvent.SaveTransaction -> {
                if (saved) return

                calculateAmount()

                if (state.value.sourceAccount == null) {
                    SnackbarManager.showMessage(
                        ResourceSnackbar(AppText.select_correct_account),
                    )
                } else if (!hasValidAmounts()) {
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
                    !(state.value.childCategory != null || state.value.parentCategory != null)
                ) {
                    SnackbarManager.showMessage(
                        ResourceSnackbar(AppText.select_correct_category),
                    )
                } else {
                    saved = true

                    if (state.value.scheduledTransaction) {
                        val amount = _state.value.amount.replace(",", ".").toMyDouble().round(2)
                        val plannedDate = state.value.plannedDate
                        val realNextDate = when (plannedDate.isWeekend()) {
                            true -> {
                                when (state.value.holidayStrategy) {
                                    HolidayStrategy.SAME_DAY -> plannedDate
                                    HolidayStrategy.PREVIOUS_WORKING_DAY -> plannedDate.getPreviousWorkingDate()
                                    HolidayStrategy.NEXT_WORKING_DAY -> plannedDate.getNextWorkingDate()
                                }
                            }

                            else -> plannedDate
                        }

                        if (!state.value.editingTransaction) {
                            // Adding scheduled transaction
                            state.value.sourceAccount?.let { sourceAccount ->
                                var scheduledTransaction = ScheduledTransaction()

                                when (state.value.transactionType) {
                                    TransactionType.INCOME, TransactionType.EXPENSE -> {
                                        val categoryId =
                                            state.value.childCategory?.id ?: state.value.parentCategory!!.id
                                        scheduledTransaction = scheduledTransaction.copy(
                                            accountId = sourceAccount.id,
                                            categoryId = categoryId,
                                            type = state.value.transactionType,
                                            sourceAmount = abs(amount),
                                            sourceCurrency = sourceAccount.currency,
                                            comment = state.value.comment,
                                            plannedNextDate = plannedDate,
                                            realNextDate = realNextDate,
                                            interval = state.value.intervalCount.toIntOrNull() ?: 1,
                                            intervalType = state.value.intervalType,
                                            count = state.value.repeatCount.toIntOrNull() ?: 0,
                                            holidayStrategy = state.value.holidayStrategy
                                        )

                                        launchCatching { scheduledTransactionDao.insert(scheduledTransaction) }
                                    }

                                    TransactionType.TRANSFER -> {
                                        state.value.targetAccount?.let { targetAccount ->
                                            val targetAmount = when (sourceAccount.currency == targetAccount.currency) {
                                                true -> amount
                                                false -> _state.value.targetAmount.toMyDouble()
                                            }

                                            scheduledTransaction = scheduledTransaction.copy(
                                                accountId = sourceAccount.id,
                                                targetAccountId = targetAccount.id,
                                                type = state.value.transactionType,
                                                sourceAmount = abs(amount),
                                                sourceCurrency = sourceAccount.currency,
                                                targetAmount = abs(targetAmount),
                                                targetCurrency = targetAccount.currency,
                                                comment = state.value.comment,
                                                plannedNextDate = plannedDate,
                                                realNextDate = realNextDate,
                                                interval = state.value.intervalCount.toIntOrNull() ?: 1,
                                                intervalType = state.value.intervalType,
                                                count = state.value.repeatCount.toIntOrNull() ?: 0,
                                                holidayStrategy = state.value.holidayStrategy
                                            )
                                            launchCatching { scheduledTransactionDao.insert(scheduledTransaction) }
                                        }
                                    }

                                    else -> {}
                                }
                            }
                        } else {
                            // Editing scheduled transaction
                            state.value.sourceAccount?.let { sourceAccount ->
                                when (state.value.transactionType) {
                                    TransactionType.INCOME, TransactionType.EXPENSE -> {
                                        val categoryId =
                                            state.value.childCategory?.id ?: state.value.parentCategory!!.id
                                        val scheduledTransaction = state.value.editedScheduledTransaction!!.copy(
                                            accountId = sourceAccount.id,
                                            categoryId = categoryId,
                                            type = state.value.transactionType,
                                            sourceAmount = abs(amount),
                                            sourceCurrency = sourceAccount.currency,
                                            comment = state.value.comment,
                                            plannedNextDate = plannedDate,
                                            realNextDate = realNextDate,
                                            interval = state.value.intervalCount.toIntOrNull() ?: 1,
                                            intervalType = state.value.intervalType,
                                            count = state.value.repeatCount.toIntOrNull() ?: 0,
                                            holidayStrategy = state.value.holidayStrategy
                                        )

                                        launchCatching { scheduledTransactionDao.update(scheduledTransaction) }
                                    }

                                    TransactionType.TRANSFER -> {
                                        state.value.targetAccount?.let { targetAccount ->
                                            val targetAmount = when (sourceAccount.currency == targetAccount.currency) {
                                                true -> amount
                                                false -> _state.value.targetAmount.toMyDouble()
                                            }

                                            val scheduledTransaction = state.value.editedScheduledTransaction!!.copy(
                                                accountId = sourceAccount.id,
                                                targetAccountId = targetAccount.id,
                                                type = state.value.transactionType,
                                                sourceAmount = abs(amount),
                                                sourceCurrency = sourceAccount.currency,
                                                targetAmount = abs(targetAmount),
                                                targetCurrency = targetAccount.currency,
                                                comment = state.value.comment,
                                                plannedNextDate = plannedDate,
                                                realNextDate = realNextDate,
                                                interval = state.value.intervalCount.toIntOrNull() ?: 1,
                                                intervalType = state.value.intervalType,
                                                count = state.value.repeatCount.toIntOrNull() ?: 0,
                                                holidayStrategy = state.value.holidayStrategy
                                            )
                                            launchCatching { scheduledTransactionDao.update(scheduledTransaction) }
                                        }
                                    }

                                    else -> {}
                                }
                            }
                        }
                    } else {
                        if (!state.value.editingTransaction) {
                            // New transaction
                            state.value.sourceAccount?.let { sourceAccount ->
                                var transaction = Transaction()
                                val amount = _state.value.amount.replace(",", ".").toMyDouble().round(2)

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
                                            state.value.childCategory?.id ?: state.value.parentCategory!!.id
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
                                                false -> _state.value.targetAmount.toMyDouble()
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
                        } else {
                            // Edit transaction
                            state.value.editedTransaction?.let { transaction ->
                                state.value.sourceAccount?.let { sourceAccount ->
                                    val targetAmount = when (transaction.type) {
                                        TransactionType.TRANSFER -> {
                                            when (sourceAccount.currency == state.value.targetAccount?.currency) {
                                                true -> _state.value.amount.toMyDouble()
                                                false -> _state.value.targetAmount.toMyDouble()
                                            }
                                        }

                                        else -> null
                                    }

                                    val updatedTransaction = transaction.copy(
                                        accountId = state.value.sourceAccount!!.id,
                                        categoryId = state.value.childCategory?.id ?: state.value.parentCategory?.id,
                                        sourceAmount = _state.value.amount.toMyDouble(),
                                        sourceCurrency = sourceAccount.currency,
                                        targetAccountId = state.value.targetAccount?.id,
                                        targetAmount = targetAmount,
                                        targetCurrency = state.value.targetAccount?.currency ?: sourceAccount.currency,
                                        comment = state.value.comment,
                                        creationTime = state.value.dateTime,
                                        creationDate = state.value.dateTime.toLocalDate()
                                    )
                                    launchCatching { transactionDao.update(updatedTransaction) }

                                    when (transaction.type) {
                                        TransactionType.INCOME, TransactionType.REFUND, TransactionType.CORRECTION -> {
                                            if (sourceAccount.id == transaction.accountId) {
                                                launchCatching {
                                                    // Debit source account with original amount (can be credit for Correction, when amount has sign for correction)
                                                    // Then credit with new amount
                                                    val newBalance = sourceAccount.balance
                                                        .minus(transaction.sourceAmount)
                                                        .plus(_state.value.amount.toMyDouble())
                                                        .round(2)
                                                    val updatedAccount = sourceAccount.copy(balance = newBalance)
                                                    accountDao.update(updatedAccount)
                                                }
                                            } else {
                                                launchCatching {
                                                    // Debit source account with original amount
                                                    val account =
                                                        accountDao.selectAccountByIdOnce(transaction.accountId)
                                                    val balance = account.balance
                                                        .minus(transaction.sourceAmount)
                                                        .round(2)
                                                    val updatedAcc = account.copy(balance = balance)
                                                    accountDao.update(updatedAcc)

                                                    // Credit with new amount
                                                    state.value.sourceAccount?.let { newAcc ->
                                                        val newBalance = newAcc.balance
                                                            .plus(_state.value.amount.toMyDouble())
                                                            .round(2)
                                                        val updatedNewAcc = newAcc.copy(balance = newBalance)
                                                        accountDao.update(updatedNewAcc)
                                                    }
                                                }
                                            }
                                        }

                                        TransactionType.EXPENSE -> {
                                            if (sourceAccount.id == transaction.accountId) {
                                                launchCatching {
                                                    // Credit source account with original amount, then debit with new amount
                                                    val newBalance = sourceAccount.balance
                                                        .plus(transaction.sourceAmount)
                                                        .minus(_state.value.amount.toMyDouble())
                                                        .round(2)
                                                    val updatedAccount = sourceAccount.copy(balance = newBalance)

                                                    accountDao.update(updatedAccount)
                                                }
                                            } else {
                                                launchCatching {
                                                    // Credit original source account with original amount
                                                    val account =
                                                        accountDao.selectAccountByIdOnce(transaction.accountId)
                                                    val balance = account.balance
                                                        .plus(transaction.sourceAmount)
                                                        .round(2)
                                                    val updatedAcc = account.copy(balance = balance)
                                                    accountDao.update(updatedAcc)

                                                    // Debit new source account with new amount
                                                    state.value.sourceAccount?.let { newAcc ->
                                                        val newBalance = newAcc.balance
                                                            .minus(_state.value.amount.toMyDouble())
                                                            .round(2)
                                                        val updatedNewAcc = newAcc.copy(balance = newBalance)
                                                        accountDao.update(updatedNewAcc)
                                                    }
                                                }
                                            }
                                        }

                                        TransactionType.TRANSFER -> {
                                            if (sourceAccount.id == transaction.accountId) {
                                                launchCatching {
                                                    // Credit source account with original amount, then debit with new amount
                                                    val newBalance = sourceAccount.balance
                                                        .plus(transaction.sourceAmount)
                                                        .minus(_state.value.amount.toMyDouble())
                                                        .round(2)
                                                    val updatedAccount = sourceAccount.copy(balance = newBalance)
                                                    accountDao.update(updatedAccount)
                                                }
                                            } else {
                                                launchCatching {
                                                    // Credit old source account with original amount
                                                    val account =
                                                        accountDao.selectAccountByIdOnce(transaction.accountId)
                                                    val balance = account.balance
                                                        .plus(transaction.sourceAmount)
                                                        .round(2)
                                                    val updatedAccount = account.copy(balance = balance)
                                                    accountDao.update(updatedAccount)

                                                    // Debit new source account with new amount
                                                    state.value.sourceAccount?.let { sourceAccount ->
                                                        val newBalance = sourceAccount.balance
                                                            .minus(_state.value.amount.toMyDouble())
                                                            .round(2)
                                                        val newSourceAcc = sourceAccount.copy(balance = newBalance)
                                                        accountDao.update(newSourceAcc)
                                                    }
                                                }
                                            }

                                            state.value.targetAccount?.let { targetAccount ->
                                                val newAmount =
                                                    when (sourceAccount.currency == targetAccount.currency) {
                                                        true -> _state.value.amount.toMyDouble()
                                                        false -> _state.value.targetAmount.toMyDouble()
                                                    }

                                                if (transaction.targetAccountId == targetAccount.id) {
                                                    launchCatching {
                                                        // Debit account with original amount then credit with new amount
                                                        val newBalance = targetAccount.balance
                                                            .minus(transaction.targetAmount ?: 0.0)
                                                            .plus(newAmount)
                                                            .round(2)
                                                        val updatedTarget = targetAccount.copy(balance = newBalance)
                                                        accountDao.update(updatedTarget)
                                                    }
                                                } else {
                                                    launchCatching {
                                                        // Debit original target account with original amount
                                                        transaction.targetAccountId?.let { targetAccountId ->
                                                            val originalAccount =
                                                                accountDao.selectAccountByIdOnce(targetAccountId)

                                                            val updatedBalance = originalAccount.balance
                                                                .minus(transaction.targetAmount ?: 0.0)
                                                                .round(2)
                                                            val updatedOriginalAcc = originalAccount.copy(
                                                                balance = updatedBalance
                                                            )
                                                            accountDao.update(updatedOriginalAcc)
                                                        }

                                                        // Credit new target account with new amount
                                                        val newBalance = targetAccount.balance
                                                            .plus(newAmount)
                                                            .round(2)
                                                        val newAccount = targetAccount.copy(balance = newBalance)
                                                        accountDao.update(newAccount)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    event.navigateUp()
                }
            }

            AddEditTransactionEvent.OpenSourceAccountPopup -> {
                _state.update { it.copy(choosingSourceAccount = true) }
            }

            AddEditTransactionEvent.OpenTargetAccountPopup -> {
                _state.update { it.copy(choosingTargetAccount = true) }
            }

            AddEditTransactionEvent.CloseAccountsPopup -> {
                _state.update { it.copy(choosingSourceAccount = false, choosingTargetAccount = false) }
            }

            AddEditTransactionEvent.OpenCategoriesPopup -> {
                _state.update { it.copy(showingCategoriesPopup = true) }
            }

            AddEditTransactionEvent.CloseCategoriesPopup -> {
                _state.update { it.copy(showingCategoriesPopup = false) }
            }

            AddEditTransactionEvent.OpenDatePicker -> {
                _state.update { it.copy(showingDatePicker = true) }
            }

            AddEditTransactionEvent.CloseDatePicker -> {
                _state.update {
                    it.copy(showingDatePicker = false)
                }
            }

            AddEditTransactionEvent.OpenTimePicker -> {
                _state.update { it.copy(showingTimePicker = true) }
            }

            AddEditTransactionEvent.CloseTimePicker -> {
                _state.update { it.copy(showingTimePicker = false) }
            }

            is AddEditTransactionEvent.SetDateTime -> {
                if (state.value.scheduledTransaction) {
                    _state.update { it.copy(plannedDate = event.date.toLocalDate()) }
                } else {
                    _state.update { it.copy(dateTime = event.date) }
                }
            }

            is AddEditTransactionEvent.SetIntervalCount -> {
                _state.update { it.copy(intervalCount = event.text) }
            }

            is AddEditTransactionEvent.SetRepeatCount -> {
                _state.update { it.copy(repeatCount = event.text) }
            }

            is AddEditTransactionEvent.SetIntervalType -> {
                _state.update { it.copy(intervalType = event.type) }
            }

            is AddEditTransactionEvent.SetHolidayStrategy -> {
                _state.update { it.copy(holidayStrategy = event.strategy) }
            }
        }
    }

    /** Transfer between accounts with different currencies has a separate target amount that must be filled */
    private fun needsTargetAmount(): Boolean {
        // Accounts are available only in the derived state
        val source = state.value.sourceAccount
        val target = state.value.targetAccount
        return _state.value.transactionType == TransactionType.TRANSFER &&
            source != null && target != null && source.currency != target.currency
    }

    /** Only Correction can be negative. A calculation still pending here could not be finished (division by zero) */
    private fun hasValidAmounts(): Boolean {
        val current = _state.value
        val amountIsValid = current.amount.isNotEmpty() &&
            current.calcOperand.isEmpty() &&
            (current.transactionType == TransactionType.CORRECTION || current.amount.toMyDouble() >= 0.0)
        return amountIsValid && (!needsTargetAmount() || current.targetAmount.toMyDouble() > 0.0)
    }

    private fun AddEditTransactionState.activeAmount(): String =
        if (enteringTargetAmount) targetAmount else amount

    private fun AddEditTransactionState.withActiveAmount(value: String): AddEditTransactionState =
        if (enteringTargetAmount) copy(targetAmount = value) else copy(amount = value)

    /** Pending calculation belongs to the active field: it is finished or, if it can't be, its operand is put back */
    private fun switchActiveAmount(target: Boolean) {
        if (_state.value.enteringTargetAmount == target) return

        calculateAmount()
        _state.update {
            val restored = if (it.calcOperand.isNotEmpty()) it.withActiveAmount(it.calcOperand) else it
            restored.copy(enteringTargetAmount = target, calcOperand = "", calcOperation = "")
        }
    }

    private fun calculatorOperation(buttonValue: String) {
        val current = _state.value
        val activeAmount = current.activeAmount()
        if (current.calcOperand.isEmpty() && activeAmount.isNotEmpty()) {
            _state.update {
                it.withActiveAmount("").copy(
                    calcOperand = activeAmount,
                    calcOperation = buttonValue
                )
            }
        } else if (current.calcOperand.isNotEmpty() && activeAmount.isEmpty()) {
            when (current.calcOperation) {
                buttonValue -> {
                    _state.update {
                        it.withActiveAmount(current.calcOperand).copy(
                            calcOperation = "",
                            calcOperand = ""
                        )
                    }
                }

                else -> {
                    _state.update { it.copy(calcOperation = buttonValue) }
                }
            }
        } else if (current.calcOperand.isNotEmpty() && activeAmount.isNotEmpty() && current.calcOperation.isEmpty()) {
            _state.update {
                it.copy(calcOperation = buttonValue)
            }
        } else {
            calculateAmount()
        }
    }

    private fun calculateAmount() {
        val activeAmount = _state.value.activeAmount()
        if ((_state.value.calcOperation.isEmpty() || _state.value.calcOperand.isEmpty() || activeAmount.isEmpty())
        ) {
            return
        } else if (_state.value.calcOperation == DIVIDE_SYMBOL && activeAmount.toMyDouble() == 0.0
        ) {
            return
        }

        val firstOperand = _state.value.calcOperand.toMyDouble()
        val secondOperand = activeAmount.toMyDouble()
        var result = 0.0

        when (_state.value.calcOperation) {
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

        _state.update { it.withActiveAmount(result.round(2).toString()).copy(calcOperand = "", calcOperation = "") }
    }
}
