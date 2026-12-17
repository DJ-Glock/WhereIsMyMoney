package ru.glockapps.whereismymoney.screens.transactions.addedit

import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import ru.glockapps.whereismymoney.common.ext.MAX_INTEGER_DIGITS
import ru.glockapps.whereismymoney.common.ext.divideAmount
import ru.glockapps.whereismymoney.common.ext.divideTransferRate
import ru.glockapps.whereismymoney.common.ext.fitsIntegerLimit
import ru.glockapps.whereismymoney.common.ext.fractionLength
import ru.glockapps.whereismymoney.common.ext.getNextWorkingDate
import ru.glockapps.whereismymoney.common.ext.getPreviousWorkingDate
import ru.glockapps.whereismymoney.common.ext.impliedRate
import ru.glockapps.whereismymoney.common.ext.isBoundedDecimalInput
import ru.glockapps.whereismymoney.common.ext.isNegative
import ru.glockapps.whereismymoney.common.ext.isPositive
import ru.glockapps.whereismymoney.common.ext.isWeekend
import ru.glockapps.whereismymoney.common.ext.isZero
import ru.glockapps.whereismymoney.common.ext.normalizeDecimalSeparator
import ru.glockapps.whereismymoney.common.ext.round
import ru.glockapps.whereismymoney.common.ext.toAmount
import ru.glockapps.whereismymoney.common.ext.toAmountString
import ru.glockapps.whereismymoney.common.ext.toTransferRateString
import ru.glockapps.whereismymoney.common.models.currency.PriceFormatter.DECIMAL_SEPARATOR
import ru.glockapps.whereismymoney.common.models.currency.PriceFormatter.FX_RATE_MAX_DECIMALS
import ru.glockapps.whereismymoney.common.models.currency.PriceFormatter.MAX_DECIMAL_LENGTH
import ru.glockapps.whereismymoney.common.snackbar.SnackbarManager
import ru.glockapps.whereismymoney.common.snackbar.SnackbarMessage.ResourceSnackbar
import ru.glockapps.whereismymoney.main.WhereIsMyMoneyViewModel
import ru.glockapps.whereismymoney.model.database.AppDatabase
import ru.glockapps.whereismymoney.model.database.dao.applyToBalances
import ru.glockapps.whereismymoney.model.database.entities.ScheduledTransaction
import ru.glockapps.whereismymoney.model.database.entities.Settings
import ru.glockapps.whereismymoney.model.database.entities.Transaction
import ru.glockapps.whereismymoney.model.database.entities.transferRate
import ru.glockapps.whereismymoney.model.defaults.Constants.DIVIDE_SYMBOL
import ru.glockapps.whereismymoney.model.defaults.Constants.MINUS_SYMBOL
import ru.glockapps.whereismymoney.model.defaults.Constants.MULTIPLY_SYMBOL
import ru.glockapps.whereismymoney.model.defaults.Constants.PLUS_SYMBOL
import ru.glockapps.whereismymoney.model.enums.transaction.HolidayStrategy
import ru.glockapps.whereismymoney.model.enums.transaction.TransactionType
import java.math.BigDecimal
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
    private var rateLookup: Job? = null
    private var replaceOnNextDigit = false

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
                            rate = transaction.transferRate()?.toTransferRateString().orEmpty(),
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
                            rate = transaction.transferRate()?.toTransferRateString().orEmpty(),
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

            is AddEditTransactionEvent.SetSourceAccountId -> selectAccount(sourceAccountId, event.id)

            is AddEditTransactionEvent.SetTargetAccountId -> selectAccount(targetAccountId, event.id)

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

                setTransactionType(newType)
            }

            is AddEditTransactionEvent.SetEditTransactionType -> setTransactionType(event.newType)

            is AddEditTransactionEvent.SetSourceAccount -> selectAccount(sourceAccountId, event.account.id)

            is AddEditTransactionEvent.SetTargetAccount -> selectAccount(targetAccountId, event.account.id)

            is AddEditTransactionEvent.SetChildCategory -> {
                _state.update { it.copy(childCategory = event.category) }
            }

            is AddEditTransactionEvent.SetNote -> {
                _state.update { it.copy(comment = event.text) }
            }

            AddEditTransactionEvent.SelectAmount -> switchActiveAmount(TransactionField.AMOUNT)

            AddEditTransactionEvent.SelectRate -> switchActiveAmount(TransactionField.RATE)

            AddEditTransactionEvent.SelectTargetAmount -> switchActiveAmount(TransactionField.TARGET_AMOUNT)

            is AddEditTransactionEvent.PressNumericButton -> appendDigit(event.buttonValue)

            AddEditTransactionEvent.PressDecimalSeparatorButton -> appendDigit(DECIMAL_SEPARATOR)

            AddEditTransactionEvent.PressNegativeButton -> {
                val value = _state.value.activeAmount()
                editValue(if (value.startsWith("-")) value.drop(1) else "-$value")
            }

            AddEditTransactionEvent.PressBackspaceButton -> editValue(_state.value.activeAmount().dropLast(1))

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

            AddEditTransactionEvent.ResetCalculator -> editValue("", reset = true)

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

                if (editorState.sourceAccount == null || editorState.sourceAccount.id != sourceAccountId.value) {
                    SnackbarManager.showMessage(
                        ResourceSnackbar(AppText.select_correct_account),
                    )
                } else if (_state.value.transactionType == TransactionType.TRANSFER &&
                    (editorState.targetAccount == null || editorState.targetAccount.id != targetAccountId.value)
                ) {
                    SnackbarManager.showMessage(ResourceSnackbar(AppText.select_correct_target_account))
                } else if (needsTargetAmount() && !_state.value.rate.rateValue().isPositive()) {
                    SnackbarManager.showMessage(ResourceSnackbar(AppText.settings_fx_override_invalid_rate))
                } else if (!hasValidAmounts()) {
                    SnackbarManager.showMessage(
                        ResourceSnackbar(AppText.enter_correct_amount),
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

                    val amount = _state.value.amount.toAmount()
                    val rate = if (needsTargetAmount()) _state.value.rate.rateValue() else null
                    val targetAmount = when {
                        _state.value.transactionType != TransactionType.TRANSFER -> null
                        rate == null -> amount
                        else -> _state.value.targetAmount.toAmount()
                    }

                    if (state.value.scheduledTransaction) {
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
                                            scheduledTransaction = scheduledTransaction.copy(
                                                accountId = sourceAccount.id,
                                                targetAccountId = targetAccount.id,
                                                type = state.value.transactionType,
                                                sourceAmount = amount.abs(),
                                                sourceCurrency = sourceAccount.currency,
                                                targetAmount = targetAmount,
                                                fxRate = rate,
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
                                            val scheduledTransaction = state.value.editedScheduledTransaction!!.copy(
                                                accountId = sourceAccount.id,
                                                targetAccountId = targetAccount.id,
                                                type = state.value.transactionType,
                                                sourceAmount = amount.abs(),
                                                sourceCurrency = sourceAccount.currency,
                                                targetAmount = targetAmount,
                                                fxRate = rate,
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
                                            transaction = transaction.copy(
                                                accountId = sourceAccount.id,
                                                targetAccountId = targetAccount.id,
                                                type = state.value.transactionType,
                                                sourceAmount = amount.abs(),
                                                sourceCurrency = sourceAccount.currency,
                                                targetAmount = targetAmount,
                                                fxRate = rate,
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
                                    val updatedTransaction = transaction.copy(
                                        accountId = state.value.sourceAccount!!.id,
                                        categoryId = categoryId,
                                        sourceAmount = _state.value.amount.toAmount(),
                                        sourceCurrency = sourceAccount.currency,
                                        targetAccountId = state.value.targetAccount?.id,
                                        targetAmount = targetAmount,
                                        fxRate = rate,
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

    private fun setTransactionType(type: TransactionType) {
        if (_state.value.transactionType == type) return
        switchActiveAmount(TransactionField.AMOUNT)
        parentCategoryId.value = null
        targetAccountId.value = null
        rateLookup?.cancel()
        _state.update {
            it.copy(
                transactionType = type,
                parentCategory = null,
                childCategory = null,
                rate = "",
                targetAmount = "",
                keepTargetAmount = false,
            )
        }
    }

    private fun selectAccount(selection: MutableStateFlow<Int?>, id: Int) {
        if (selection.value == id) return
        switchActiveAmount(TransactionField.AMOUNT)
        selection.value = id
        rateLookup?.cancel()
        _state.update { it.copy(rate = "", targetAmount = "", keepTargetAmount = false) }
        if (_state.value.transactionType != TransactionType.TRANSFER) return
        val sourceId = sourceAccountId.value ?: return
        val targetId = targetAccountId.value ?: return

        // Snapshot only on account changes. Background refreshes must not overwrite manual input.
        rateLookup = launchCatching {
            val source = accountDao.selectAccountByIdOnce(sourceId).currency
            val target = accountDao.selectAccountByIdOnce(targetId).currency
            if (source == target) return@launchCatching
            val rate = fxRateDao.getLatestFxRates().first()
                .firstOrNull { it.baseCcy == source && it.targetCcy == target }?.rate ?: BigDecimal.ONE
            _state.update { it.copy(rate = rate.toTransferRateString()).convertAmount() }
        }
    }

    private fun String.rateValue() = normalizeDecimalSeparator().toBigDecimalOrNull() ?: BigDecimal.ZERO

    private fun AddEditTransactionState.convertAmount(): AddEditTransactionState {
        val quote = rate.rateValue()
        // A quote can arrive while the user is typing the second operand.
        val source = if (activeField == TransactionField.AMOUNT && calcOperand.isNotEmpty()) calcOperand else amount
        val converted = if (source.any(Char::isDigit) && quote.isPositive()) {
            (source.toAmount() * quote).round(MAX_DECIMAL_LENGTH)
                .takeIf { it.fitsIntegerLimit() }?.toAmountString().orEmpty()
        } else {
            ""
        }
        return copy(targetAmount = converted)
    }

    private fun AddEditTransactionState.activeAmount(): String = when (activeField) {
        TransactionField.AMOUNT -> amount
        TransactionField.RATE -> rate
        TransactionField.TARGET_AMOUNT -> targetAmount
    }

    /** The second operand is temporary. Only a committed value may change the other two fields. */
    private fun AddEditTransactionState.withFieldText(value: String): AddEditTransactionState = when (activeField) {
        TransactionField.AMOUNT -> copy(amount = value)
        TransactionField.RATE -> copy(rate = value)
        TransactionField.TARGET_AMOUNT -> copy(targetAmount = value)
    }

    private fun AddEditTransactionState.commitValue(value: String): AddEditTransactionState {
        val updated = withFieldText(value).copy(calcOperand = "", calcOperation = "")
        if (transactionType != TransactionType.TRANSFER) return updated
        if (activeField == TransactionField.TARGET_AMOUNT || keepTargetAmount) {
            val quote = impliedRate(updated.amount.toAmount(), updated.targetAmount.toAmount())
            return updated.copy(rate = quote?.toTransferRateString().orEmpty())
        }
        return updated.convertAmount()
    }

    private fun AddEditTransactionState.cancelCalculation(): AddEditTransactionState =
        if (calcOperand.isEmpty()) this else withFieldText(calcOperand).copy(calcOperand = "", calcOperation = "")

    private fun AddEditTransactionState.inputDecimals() =
        if (activeField == TransactionField.RATE) FX_RATE_MAX_DECIMALS else MAX_DECIMAL_LENGTH

    private fun appendDigit(key: String) {
        val current = _state.value
        val value = if (replaceOnNextDigit) "" else current.activeAmount()
        when {
            key == DECIMAL_SEPARATOR && !value.contains(DECIMAL_SEPARATOR) -> editValue(value + key)
            key.singleOrNull()?.isDigit() != true -> return
            value.contains(DECIMAL_SEPARATOR) -> if (value.fractionLength() < current.inputDecimals()) editValue(value + key)
            value == "0" -> editValue(key)
            value.removePrefix("-").length < MAX_INTEGER_DIGITS -> editValue(value + key)
        }
    }

    private fun editValue(value: String, reset: Boolean = false) {
        replaceOnNextDigit = false
        if (_state.value.activeField != TransactionField.AMOUNT) rateLookup?.cancel()
        _state.update {
            if (reset || it.calcOperand.isEmpty()) it.commitValue(value) else it.withFieldText(value)
        }
    }

    /** Finish a pending calculation or restore the operand before switching fields. */
    private fun switchActiveAmount(field: TransactionField) {
        if (_state.value.activeField == field) return
        calculateAmount()
        _state.update {
            val restored = it.cancelCalculation()
            restored.copy(
                activeField = field,
                keepTargetAmount = field == TransactionField.AMOUNT && restored.rate.isEmpty() &&
                    restored.targetAmount.toAmount().isPositive(),
            )
        }
        // A digit replaces the suggested value. Backspace still edits it one digit at a time.
        replaceOnNextDigit = field != TransactionField.AMOUNT
    }

    private fun calculatorOperation(buttonValue: String) {
        replaceOnNextDigit = false
        val current = _state.value
        if (current.activeField != TransactionField.AMOUNT) rateLookup?.cancel()
        val activeAmount = current.activeAmount()
        if (current.calcOperand.isEmpty() && activeAmount.isNotEmpty()) {
            _state.update {
                it.withFieldText("").copy(
                    calcOperand = activeAmount,
                    calcOperation = buttonValue,
                )
            }
        } else if (current.calcOperand.isNotEmpty() && activeAmount.isEmpty()) {
            _state.update {
                if (it.calcOperation == buttonValue) it.cancelCalculation() else it.copy(calcOperation = buttonValue)
            }
        } else {
            calculateAmount()
        }
    }

    private fun calculateAmount() {
        val current = _state.value
        val activeAmount = current.activeAmount()
        if (current.calcOperation.isEmpty() || current.calcOperand.isEmpty() || activeAmount.isEmpty()) return

        fun parse(value: String) =
            if (current.activeField == TransactionField.RATE) value.rateValue() else value.toAmount()

        val firstOperand = parse(current.calcOperand)
        val secondOperand = parse(activeAmount)
        val isRate = current.activeField == TransactionField.RATE
        val result = when (current.calcOperation) {
            PLUS_SYMBOL -> firstOperand + secondOperand

            MINUS_SYMBOL -> firstOperand - secondOperand

            MULTIPLY_SYMBOL -> firstOperand * secondOperand

            DIVIDE_SYMBOL -> {
                if (secondOperand.isZero()) return
                if (isRate) {
                    firstOperand.divideTransferRate(secondOperand, current.amount.toAmount())
                } else {
                    firstOperand.divideAmount(secondOperand)
                }
            }

            else -> return
        }

        val rounded = if (isRate) result else result.round(MAX_DECIMAL_LENGTH)
        if (!rounded.fitsIntegerLimit()) {
            // Keep both operands so the user can correct the expression before saving.
            SnackbarManager.showMessage(ResourceSnackbar(AppText.enter_correct_amount))
            return
        }
        val value = if (isRate) rounded.toTransferRateString() else rounded.toAmountString()
        _state.update { it.commitValue(value) }
    }
}
