package ru.glockapps.whereismymoney.screens.transactions.addedit

import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import ru.glockapps.whereismymoney.common.ext.MAX_INTEGER_DIGITS
import ru.glockapps.whereismymoney.common.ext.divideAmount
import ru.glockapps.whereismymoney.common.ext.fitsIntegerLimit
import ru.glockapps.whereismymoney.common.ext.getNextWorkingDate
import ru.glockapps.whereismymoney.common.ext.getPreviousWorkingDate
import ru.glockapps.whereismymoney.common.ext.isBoundedDecimalInput
import ru.glockapps.whereismymoney.common.ext.isNegative
import ru.glockapps.whereismymoney.common.ext.isPositive
import ru.glockapps.whereismymoney.common.ext.isWeekend
import ru.glockapps.whereismymoney.common.ext.isZero
import ru.glockapps.whereismymoney.common.ext.round
import ru.glockapps.whereismymoney.common.ext.toAmount
import ru.glockapps.whereismymoney.common.ext.toAmountString
import ru.glockapps.whereismymoney.common.models.currency.PriceFormatter.DECIMAL_SEPARATOR
import ru.glockapps.whereismymoney.common.models.currency.PriceFormatter.MAX_DECIMAL_LENGTH
import ru.glockapps.whereismymoney.common.snackbar.SnackbarManager
import ru.glockapps.whereismymoney.common.snackbar.SnackbarMessage.ResourceSnackbar
import ru.glockapps.whereismymoney.main.WhereIsMyMoneyViewModel
import ru.glockapps.whereismymoney.model.database.AppDatabase
import ru.glockapps.whereismymoney.model.database.dao.applyToBalances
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
import ru.glockapps.whereismymoney.R.string as AppText

@HiltViewModel
class AddEditTransactionViewModel @Inject constructor(private val appDatabase: AppDatabase) :
    WhereIsMyMoneyViewModel(appDatabase) {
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
        flow2 = parentCategoryId.flatMapLatest { id ->
            if (id == null) {
                flowOf(null)
            } else {
                combine(categoryDao.selectCategoryById(id), categoryDao.selectActiveChildCategories(id), ::Pair)
            }
        },
        flow3 = settingsDao.selectSettings()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), Settings()),
        flow4 = fxRateDao.getLatestFxRates()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()),
    ) { state, categoryAndChildren, settings, fxRates ->
        state.copy(
            parentCategory = categoryAndChildren?.first,
            childCategories = categoryAndChildren?.second.orEmpty().sortedBy { it.position },
            settings = settings,
            fxRates = fxRates,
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
        },
    ) { state, accountsWithGroups, parentCategories, sourceAccount, targetAccount ->
        state.copy(
            groupsAndAccounts = accountsWithGroups,
            parentCategories = parentCategories,
            sourceAccount = sourceAccount,
            targetAccount = targetAccount,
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
                            amount = transaction.sourceAmount.toAmountString(),
                            targetAmount = transaction.targetAmount?.toAmountString() ?: "",
                            comment = transaction.comment,
                            dateTime = transaction.creationTime,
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
                            amount = expense.sourceAmount.toAmountString(),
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
                            amount = transaction.sourceAmount.toAmountString(),
                            targetAmount = transaction.targetAmount?.toAmountString() ?: "",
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
                        targetAmount = "",
                    )
                }
                parentCategoryId.value = null
            }

            is AddEditTransactionEvent.SetEditTransactionType -> {
                if (_state.value.transactionType != event.newType) {
                    parentCategoryId.value = null
                    _state.update { it.copy(parentCategory = null, childCategory = null) }
                }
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

                if (buttonValue.singleOrNull()?.isDigit() == true) {
                    if (!value.contains(DECIMAL_SEPARATOR)) {
                        if (value.removePrefix("-").length >= MAX_INTEGER_DIGITS) return
                        if (value.isEmpty() || value == "0") {
                            newValue = buttonValue
                        } else {
                            newValue += buttonValue
                        }
                    } else if ((
                            value.substring(
                                value.indexOf(DECIMAL_SEPARATOR),
                                value.length,
                            ).length
                            ) <= MAX_DECIMAL_LENGTH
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

            AddEditTransactionEvent.DismissSubcategoryRequiredDialog -> {
                _state.update { it.copy(showingSubcategoryRequiredDialog = false) }
            }

            is AddEditTransactionEvent.SaveTransaction -> {
                if (saved || _state.value.showingSubcategoryRequiredDialog) return

                calculateAmount()

                val editorState = state.value
                val requiresCategory = when (_state.value.transactionType) {
                    TransactionType.INCOME, TransactionType.EXPENSE, TransactionType.REFUND -> true
                    TransactionType.TRANSFER, TransactionType.CORRECTION -> false
                }
                val parent = editorState.parentCategory?.takeIf { it.id == parentCategoryId.value }
                val child = _state.value.childCategory?.takeIf { parent != null && it.parentCategoryId == parent.id }
                val categoryId = child?.id ?: parent?.id

                if (editorState.sourceAccount == null) {
                    SnackbarManager.showMessage(
                        ResourceSnackbar(AppText.select_correct_account),
                    )
                } else if (!hasValidAmounts()) {
                    SnackbarManager.showMessage(
                        ResourceSnackbar(AppText.enter_correct_amount),
                    )
                } else if (state.value.transactionType == TransactionType.TRANSFER &&
                    state.value.targetAccount == null
                ) {
                    SnackbarManager.showMessage(
                        ResourceSnackbar(AppText.select_correct_target_account),
                    )
                } else if (requiresCategory && categoryId == null) {
                    SnackbarManager.showMessage(
                        ResourceSnackbar(AppText.select_correct_category),
                    )
                } else if (requiresCategory && !editorState.editingTransaction &&
                    child == null && editorState.childCategories.isNotEmpty()
                ) {
                    _state.update { it.copy(showingSubcategoryRequiredDialog = true) }
                } else {
                    saved = true

                    if (state.value.scheduledTransaction) {
                        val amount = _state.value.amount.toAmount()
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
                                        scheduledTransaction = scheduledTransaction.copy(
                                            accountId = sourceAccount.id,
                                            categoryId = categoryId,
                                            type = state.value.transactionType,
                                            sourceAmount = amount.abs(),
                                            sourceCurrency = sourceAccount.currency,
                                            comment = state.value.comment,
                                            plannedNextDate = plannedDate,
                                            plannedDayOfMonth = plannedDate.dayOfMonth,
                                            realNextDate = realNextDate,
                                            interval = state.value.intervalCount.toIntOrNull() ?: 1,
                                            intervalType = state.value.intervalType,
                                            count = state.value.repeatCount.toIntOrNull() ?: 0,
                                            holidayStrategy = state.value.holidayStrategy,
                                        )

                                        launchCatching { scheduledTransactionDao.insert(scheduledTransaction) }
                                    }

                                    TransactionType.TRANSFER -> {
                                        state.value.targetAccount?.let { targetAccount ->
                                            val targetAmount = when (sourceAccount.currency == targetAccount.currency) {
                                                true -> amount
                                                false -> _state.value.targetAmount.toAmount()
                                            }

                                            scheduledTransaction = scheduledTransaction.copy(
                                                accountId = sourceAccount.id,
                                                targetAccountId = targetAccount.id,
                                                type = state.value.transactionType,
                                                sourceAmount = amount.abs(),
                                                sourceCurrency = sourceAccount.currency,
                                                targetAmount = targetAmount.abs(),
                                                targetCurrency = targetAccount.currency,
                                                comment = state.value.comment,
                                                plannedNextDate = plannedDate,
                                                plannedDayOfMonth = plannedDate.dayOfMonth,
                                                realNextDate = realNextDate,
                                                interval = state.value.intervalCount.toIntOrNull() ?: 1,
                                                intervalType = state.value.intervalType,
                                                count = state.value.repeatCount.toIntOrNull() ?: 0,
                                                holidayStrategy = state.value.holidayStrategy,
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
                                        val scheduledTransaction = state.value.editedScheduledTransaction!!.copy(
                                            accountId = sourceAccount.id,
                                            categoryId = categoryId,
                                            type = state.value.transactionType,
                                            sourceAmount = amount.abs(),
                                            sourceCurrency = sourceAccount.currency,
                                            comment = state.value.comment,
                                            plannedNextDate = plannedDate,
                                            plannedDayOfMonth = plannedDate.dayOfMonth,
                                            realNextDate = realNextDate,
                                            interval = state.value.intervalCount.toIntOrNull() ?: 1,
                                            intervalType = state.value.intervalType,
                                            count = state.value.repeatCount.toIntOrNull() ?: 0,
                                            holidayStrategy = state.value.holidayStrategy,
                                        )

                                        launchCatching { scheduledTransactionDao.update(scheduledTransaction) }
                                    }

                                    TransactionType.TRANSFER -> {
                                        state.value.targetAccount?.let { targetAccount ->
                                            val targetAmount = when (sourceAccount.currency == targetAccount.currency) {
                                                true -> amount
                                                false -> _state.value.targetAmount.toAmount()
                                            }

                                            val scheduledTransaction = state.value.editedScheduledTransaction!!.copy(
                                                accountId = sourceAccount.id,
                                                targetAccountId = targetAccount.id,
                                                type = state.value.transactionType,
                                                sourceAmount = amount.abs(),
                                                sourceCurrency = sourceAccount.currency,
                                                targetAmount = targetAmount.abs(),
                                                targetCurrency = targetAccount.currency,
                                                comment = state.value.comment,
                                                plannedNextDate = plannedDate,
                                                plannedDayOfMonth = plannedDate.dayOfMonth,
                                                realNextDate = realNextDate,
                                                interval = state.value.intervalCount.toIntOrNull() ?: 1,
                                                intervalType = state.value.intervalType,
                                                count = state.value.repeatCount.toIntOrNull() ?: 0,
                                                holidayStrategy = state.value.holidayStrategy,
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
                                val amount = _state.value.amount.toAmount()

                                when (state.value.transactionType) {
                                    TransactionType.INCOME, TransactionType.EXPENSE, TransactionType.REFUND -> {
                                        transaction = transaction.copy(
                                            accountId = sourceAccount.id,
                                            categoryId = categoryId,
                                            type = state.value.transactionType,
                                            sourceAmount = amount.abs(),
                                            sourceCurrency = sourceAccount.currency,
                                            comment = state.value.comment,
                                            creationTime = state.value.dateTime,
                                            creationDate = state.value.dateTime.toLocalDate(),
                                        )
                                    }

                                    TransactionType.TRANSFER -> {
                                        state.value.targetAccount?.let { targetAccount ->
                                            val targetAmount = when (sourceAccount.currency == targetAccount.currency) {
                                                true -> amount
                                                false -> _state.value.targetAmount.toAmount()
                                            }

                                            transaction = transaction.copy(
                                                accountId = sourceAccount.id,
                                                targetAccountId = targetAccount.id,
                                                type = state.value.transactionType,
                                                sourceAmount = amount.abs(),
                                                sourceCurrency = sourceAccount.currency,
                                                targetAmount = targetAmount.abs(),
                                                targetCurrency = targetAccount.currency,
                                                comment = state.value.comment,
                                                creationTime = state.value.dateTime,
                                                creationDate = state.value.dateTime.toLocalDate(),
                                            )
                                        }
                                    }

                                    TransactionType.CORRECTION -> {
                                        transaction = transaction.copy(
                                            accountId = sourceAccount.id,
                                            type = state.value.transactionType,
                                            sourceCurrency = sourceAccount.currency,
                                            comment = state.value.comment,
                                            creationTime = state.value.dateTime,
                                            creationDate = state.value.dateTime.toLocalDate(),
                                        )
                                    }
                                }

                                launchCatching {
                                    appDatabase.withTransaction {
                                        val newTransaction = when (transaction.type) {
                                            // Correction stores the difference with the balance it replaces
                                            TransactionType.CORRECTION -> {
                                                val balance = accountDao.selectAccountByIdOnce(sourceAccount.id).balance
                                                transaction.copy(sourceAmount = (amount - balance).round(2))
                                            }

                                            else -> transaction
                                        }

                                        transactionDao.insert(newTransaction)
                                        accountDao.applyToBalances(newTransaction)
                                    }
                                }
                            }
                        } else {
                            // Edit transaction
                            state.value.editedTransaction?.let { transaction ->
                                state.value.sourceAccount?.let { sourceAccount ->
                                    val targetAmount = when (transaction.type) {
                                        TransactionType.TRANSFER -> {
                                            when (sourceAccount.currency == state.value.targetAccount?.currency) {
                                                true -> _state.value.amount.toAmount()
                                                false -> _state.value.targetAmount.toAmount()
                                            }
                                        }

                                        else -> null
                                    }

                                    val updatedTransaction = transaction.copy(
                                        accountId = state.value.sourceAccount!!.id,
                                        categoryId = categoryId,
                                        sourceAmount = _state.value.amount.toAmount(),
                                        sourceCurrency = sourceAccount.currency,
                                        targetAccountId = state.value.targetAccount?.id,
                                        targetAmount = targetAmount,
                                        targetCurrency = state.value.targetAccount?.currency ?: sourceAccount.currency,
                                        comment = state.value.comment,
                                        creationTime = state.value.dateTime,
                                        creationDate = state.value.dateTime.toLocalDate(),
                                    )

                                    launchCatching {
                                        appDatabase.withTransaction {
                                            transactionDao.update(updatedTransaction)
                                            accountDao.applyToBalances(transaction, sign = -1)
                                            accountDao.applyToBalances(updatedTransaction)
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

    /** Only corrections may be negative. Unfinished calculations include overflow and division by zero. */
    private fun hasValidAmounts(): Boolean {
        val current = _state.value
        val amountIsValid = current.amount.isBoundedDecimalInput() && current.amount.any(Char::isDigit) &&
            current.calcOperand.isEmpty() &&
            (current.transactionType == TransactionType.CORRECTION || !current.amount.toAmount().isNegative())
        return amountIsValid && (!needsTargetAmount() || current.targetAmount.toAmount().isPositive())
    }

    private fun AddEditTransactionState.activeAmount(): String = if (enteringTargetAmount) targetAmount else amount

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
                    calcOperation = buttonValue,
                )
            }
        } else if (current.calcOperand.isNotEmpty() && activeAmount.isEmpty()) {
            when (current.calcOperation) {
                buttonValue -> {
                    _state.update {
                        it.withActiveAmount(current.calcOperand).copy(
                            calcOperation = "",
                            calcOperand = "",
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
        if ((_state.value.calcOperation.isEmpty() || _state.value.calcOperand.isEmpty() || activeAmount.isEmpty())) {
            return
        } else if (_state.value.calcOperation == DIVIDE_SYMBOL && activeAmount.toAmount().isZero()) {
            return
        }

        val firstOperand = _state.value.calcOperand.toAmount()
        val secondOperand = activeAmount.toAmount()
        val result = when (_state.value.calcOperation) {
            PLUS_SYMBOL -> firstOperand + secondOperand
            MINUS_SYMBOL -> firstOperand - secondOperand
            MULTIPLY_SYMBOL -> firstOperand * secondOperand
            DIVIDE_SYMBOL -> firstOperand.divideAmount(secondOperand)
            else -> return
        }.round(MAX_DECIMAL_LENGTH)

        if (!result.fitsIntegerLimit()) {
            // Keep both operands so the user can correct the expression before saving.
            SnackbarManager.showMessage(ResourceSnackbar(AppText.enter_correct_amount))
            return
        }
        _state.update { it.withActiveAmount(result.toAmountString()).copy(calcOperand = "", calcOperation = "") }
    }
}
