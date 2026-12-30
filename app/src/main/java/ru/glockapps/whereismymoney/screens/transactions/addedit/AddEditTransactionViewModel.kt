package ru.glockapps.whereismymoney.screens.transactions.addedit

import android.database.sqlite.SQLiteException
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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import ru.glockapps.whereismymoney.common.ext.MAX_INTEGER_DIGITS
import ru.glockapps.whereismymoney.common.ext.fitsIntegerLimit
import ru.glockapps.whereismymoney.common.ext.fractionLength
import ru.glockapps.whereismymoney.common.ext.impliedRate
import ru.glockapps.whereismymoney.common.ext.isBoundedDecimalInput
import ru.glockapps.whereismymoney.common.ext.isNegative
import ru.glockapps.whereismymoney.common.ext.isPositive
import ru.glockapps.whereismymoney.common.ext.round
import ru.glockapps.whereismymoney.common.ext.toAmount
import ru.glockapps.whereismymoney.common.ext.toAmountString
import ru.glockapps.whereismymoney.common.ext.toTransferRateString
import ru.glockapps.whereismymoney.common.models.currency.PriceFormatter.BALANCE_DECIMAL_LENGTH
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
    private val bankNotificationDao = appDatabase.bankNotificationDao()

    private var nextLineId = 1
    private val sourceAccountId = MutableStateFlow<Int?>(null)
    private val targetAccountId = MutableStateFlow<Int?>(null)
    private val _state = MutableStateFlow(AddEditTransactionState())

    private var rateLookup: Job? = null
    private var replaceOnNextDigit = false

    private val _state1 = combine(
        flow = _state,
        flow2 = categoryDao.selectAllCategories().map { categories ->
            val parents = categories.filter { it.parentCategoryId == null }
            val children = categories.filter { !it.archived && it.parentCategoryId != null }
                .sortedBy { it.position }
                .groupBy { requireNotNull(it.parentCategoryId) }
            parents to children
        },
        flow3 = settingsDao.selectSettings()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), Settings()),
        flow4 = fxRateDao.getLatestFxRates()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()),
    ) { state, categories, settings, fxRates ->
        state.copy(
            parentCategories = categories.first,
            childrenByParent = categories.second,
            settings = settings,
            fxRates = fxRates,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AddEditTransactionState())

    @OptIn(ExperimentalCoroutinesApi::class)
    val state = combine(
        flow = _state1,
        flow2 = accountDao.selectActiveAccountsWithGroups(),
        flow3 = sourceAccountId.flatMapLatest {
            it?.let(accountDao::selectAccountById) ?: flowOf(null)
        },
        flow4 = targetAccountId.flatMapLatest {
            it?.let(accountDao::selectAccountById) ?: flowOf(null)
        },
    ) { state, accountsWithGroups, sourceAccount, targetAccount ->
        state.copy(
            groupsAndAccounts = accountsWithGroups,
            sourceAccount = sourceAccount,
            targetAccount = targetAccount,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AddEditTransactionState())

    /** Selects the category of an existing transaction: its parent category and, if it is a child one, itself */
    private suspend fun selectCategory(transactionCategoryId: Int) {
        val parentCategory = categoryDao.selectParentCategoryOrSelfByIdOnce(transactionCategoryId)
        val child = if (transactionCategoryId == parentCategory.id) null
            else categoryDao.selectCategoryByIdOnce(transactionCategoryId)
        _state.update { state ->
            state.updateLine { it.copy(parentCategoryId = parentCategory.id, childCategory = child) }
        }
    }

    fun onEvent(event: AddEditTransactionEvent) {
        if (_state.value.saveState != TransactionSaveState.IDLE) return
        when (event) {
            is AddEditTransactionEvent.SetBankDraftId -> {
                if (_state.value.bankDraftId != null) return
                launchOnce(event) {
                    val notification = try {
                        bankNotificationDao.reviewableById(event.id)
                    } catch (_: SQLiteException) {
                        null
                    }
                    val draft = notification?.draft
                    if (notification == null || draft == null) {
                        draftUnavailable()
                        return@launchOnce
                    }
                    val suggestion = draft.suggestedCategoryId?.let { parentId ->
                        appDatabase.notificationRuleDao().selection(parentId, draft.suggestedSubcategoryId)
                    }
                    sourceAccountId.value = draft.accountId
                    targetAccountId.value = draft.targetAccountId
                    _state.value = AddEditTransactionState(
                        bankDraftId = event.id,
                        transactionType = draft.type,
                        lines = listOf(
                            TransactionLine(
                                parentCategoryId = suggestion?.parent?.id,
                                childCategory = suggestion?.child,
                                amount = draft.amount.toAmountString(),
                            ),
                        ),
                        comment = draft.merchant,
                        dateTime = notification.postedAt,
                    )
                    if (draft.type == TransactionType.TRANSFER) loadTransferRate()
                }
            }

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
                            activeLineId = 0,
                            lines = listOf(TransactionLine(amount = transaction.sourceAmount.toAmountString())),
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
                            activeLineId = 0,
                            lines = listOf(TransactionLine(amount = expense.sourceAmount.toAmountString())),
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
                            activeLineId = 0,
                            lines = listOf(TransactionLine(amount = transaction.sourceAmount.toAmountString())),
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
                _state.update { state ->
                    state.updateLine { it.copy(parentCategoryId = event.id, childCategory = null) }
                }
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
                if (event.lineId != null && !selectLine(event.lineId)) return
                _state.update { state -> state.updateLine { it.copy(childCategory = event.category) } }
            }

            is AddEditTransactionEvent.SetNote -> {
                _state.update { it.copy(comment = event.text) }
            }

            AddEditTransactionEvent.AddLine -> {
                if (!_state.value.canAddLines || !finishLine()) return
                val line = TransactionLine(id = nextLineId++)
                _state.update { it.copy(lines = it.lines + line, activeLineId = line.id) }
            }

            is AddEditTransactionEvent.RemoveLine -> {
                val current = _state.value
                val index = current.lines.indexOfFirst { it.id == event.id }
                if (index <= 0) return
                val remaining = current.lines.filterNot { it.id == event.id }
                _state.value = if (event.id == current.activeLineId) {
                    current.copy(
                        lines = remaining,
                        activeLineId = remaining[index - 1].id,
                        calcOperand = "",
                        calcOperation = "",
                    )
                } else current.copy(lines = remaining)
            }

            is AddEditTransactionEvent.SelectLine -> selectLine(event.id)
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
                if (_state.value.bankDraftId != null || _state.value.lines.size > 1) return
                val newState = _state.value.scheduledTransaction.not()
                _state.update { it.copy(scheduledTransaction = newState) }
            }

            AddEditTransactionEvent.DismissSubcategoryRequiredDialog -> {
                _state.update { it.copy(showingSubcategoryRequiredDialog = false) }
            }

            AddEditTransactionEvent.SaveTransaction -> {
                if (_state.value.showingSubcategoryRequiredDialog || !finishLine()) return

                val editorState = state.value
                val current = _state.value
                // Draft accounts are fixed. A missing account cannot be replaced in the editor.
                if (current.bankDraftId != null && (editorState.sourceAccount == null ||
                        (current.transactionType == TransactionType.TRANSFER && editorState.targetAccount == null))
                ) {
                    draftUnavailable()
                    return
                }
                if (editorState.sourceAccount == null || editorState.sourceAccount.id != sourceAccountId.value) {
                    focusInvalidLine(current.lines.first().id)
                    SnackbarManager.showMessage(
                        ResourceSnackbar(AppText.select_correct_account),
                    )
                } else if (_state.value.transactionType == TransactionType.TRANSFER &&
                    (editorState.targetAccount == null || editorState.targetAccount.id != targetAccountId.value)
                ) {
                    SnackbarManager.showMessage(ResourceSnackbar(AppText.select_correct_target_account))
                } else if (needsTargetAmount() && !_state.value.rate.rateValue().isPositive()) {
                    SnackbarManager.showMessage(ResourceSnackbar(AppText.settings_fx_override_invalid_rate))
                } else {
                    val entries = validateLines(current, editorState) ?: return

                    val amount = entries.first().amount
                    val categoryId = entries.first().categoryId
                    val rate = if (needsTargetAmount()) _state.value.rate.rateValue() else null
                    val targetAmount = when {
                        _state.value.transactionType != TransactionType.TRANSFER -> null
                        rate == null -> amount
                        else -> _state.value.targetAmount.toAmount()
                    }

                    if (state.value.scheduledTransaction) {
                        val plannedDate = state.value.plannedDate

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
                                            interval = state.value.intervalCount.toIntOrNull() ?: 1,
                                            intervalType = state.value.intervalType,
                                            count = state.value.repeatCount.toIntOrNull() ?: 0,
                                            holidayStrategy = state.value.holidayStrategy,
                                        )

                                        persist { scheduledTransactionDao.save(scheduledTransaction) }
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
                                                interval = state.value.intervalCount.toIntOrNull() ?: 1,
                                                intervalType = state.value.intervalType,
                                                count = state.value.repeatCount.toIntOrNull() ?: 0,
                                                holidayStrategy = state.value.holidayStrategy,
                                            )
                                            persist { scheduledTransactionDao.save(scheduledTransaction) }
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
                                            interval = state.value.intervalCount.toIntOrNull() ?: 1,
                                            intervalType = state.value.intervalType,
                                            count = state.value.repeatCount.toIntOrNull() ?: 0,
                                            holidayStrategy = state.value.holidayStrategy,
                                        )

                                        persist { scheduledTransactionDao.save(scheduledTransaction) }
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
                                                interval = state.value.intervalCount.toIntOrNull() ?: 1,
                                                intervalType = state.value.intervalType,
                                                count = state.value.repeatCount.toIntOrNull() ?: 0,
                                                holidayStrategy = state.value.holidayStrategy,
                                            )
                                            persist { scheduledTransactionDao.save(scheduledTransaction) }
                                        }
                                    }

                                    else -> {}
                                }
                            }
                        }
                    } else {
                        if (!state.value.editingTransaction) {
                            val source = editorState.sourceAccount
                            val base = Transaction(
                                accountId = source.id,
                                type = current.transactionType,
                                sourceCurrency = source.currency,
                                comment = current.comment,
                                creationTime = current.dateTime,
                                creationDate = current.dateTime.toLocalDate(),
                            )
                            val transactions = when (current.transactionType) {
                                TransactionType.INCOME, TransactionType.EXPENSE, TransactionType.REFUND ->
                                    entries.map { base.copy(categoryId = it.categoryId, sourceAmount = it.amount.abs()) }

                                TransactionType.TRANSFER -> {
                                    val target = requireNotNull(editorState.targetAccount)
                                    listOf(
                                        base.copy(
                                            targetAccountId = target.id,
                                            sourceAmount = amount.abs(),
                                            targetAmount = targetAmount,
                                            fxRate = rate,
                                            targetCurrency = target.currency,
                                        )
                                    )
                                }

                                TransactionType.CORRECTION -> listOf(base)
                            }

                            persist {
                                appDatabase.withTransaction {
                                    current.bankDraftId?.let { id ->
                                        val draft = bankNotificationDao.reviewableById(id)?.draft
                                        if (draft == null || draft.type != current.transactionType ||
                                            draft.accountId != source.id || draft.currency != source.currency ||
                                            draft.targetAccountId != editorState.targetAccount?.id ||
                                            draft.targetCurrency != editorState.targetAccount?.currency ||
                                            !bankNotificationDao.finish(id)
                                        ) {
                                            throw DraftUnavailableException()
                                        }
                                    }
                                    for (transaction in transactions) {
                                        val record = if (transaction.type == TransactionType.CORRECTION) {
                                            val balance = accountDao.selectAccountByIdOnce(source.id).balance
                                            transaction.copy(sourceAmount = (amount - balance).round(BALANCE_DECIMAL_LENGTH))
                                        } else transaction
                                        transactionDao.insert(record)
                                        accountDao.applyToBalances(record)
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

                                    persist {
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

            is AddEditTransactionEvent.OpenCategoriesPopup -> {
                if (selectLine(event.lineId)) _state.update { it.copy(showingCategoriesPopup = true) }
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

    private class DraftUnavailableException : IllegalStateException()

    private fun draftUnavailable() {
        _state.update { it.copy(saveState = TransactionSaveState.DRAFT_UNAVAILABLE) }
        SnackbarManager.showMessage(AppText.draft_unavailable)
    }

    private fun persist(write: suspend () -> Unit) {
        // Lock synchronously, before the next tap can reach the editor.
        _state.update { it.copy(saveState = TransactionSaveState.SAVING) }
        launchCatching {
            try {
                write()
                _state.update { it.copy(saveState = TransactionSaveState.SAVED) }
            } catch (_: DraftUnavailableException) {
                draftUnavailable()
            } catch (e: Exception) {
                _state.update { it.copy(saveState = TransactionSaveState.IDLE) }
                throw e
            }
        }
    }

    private data class ValidatedLine(val amount: BigDecimal, val categoryId: Int?)

    private fun focusInvalidLine(id: Int, subcategoryRequired: Boolean = false) {
        _state.update {
            it.copy(
                activeLineId = id,
                validationAttempt = it.validationAttempt + 1,
                showingSubcategoryRequiredDialog = subcategoryRequired,
            )
        }
    }

    private fun validateLines(
        current: AddEditTransactionState,
        editor: AddEditTransactionState,
    ): List<ValidatedLine>? {
        val requiresCategory = when (current.transactionType) {
            TransactionType.INCOME, TransactionType.EXPENSE, TransactionType.REFUND -> true
            TransactionType.TRANSFER, TransactionType.CORRECTION -> false
        }
        if (needsTargetAmount() && !current.targetAmount.toAmount().isPositive()) {
            SnackbarManager.showMessage(AppText.enter_correct_amount)
            return null
        }
        return current.lines.map { line ->
            val amount = line.amount.toAmount()
            if (!line.amount.isBoundedDecimalInput() || !line.amount.any(Char::isDigit) ||
                (current.bankDraftId != null && !amount.isPositive()) ||
                (current.transactionType != TransactionType.CORRECTION && amount.isNegative())
            ) {
                focusInvalidLine(line.id)
                SnackbarManager.showMessage(AppText.enter_correct_amount)
                return null
            }
            val parent = editor.parentOf(line)
            if (requiresCategory && parent == null) {
                focusInvalidLine(line.id)
                SnackbarManager.showMessage(AppText.select_correct_category)
                return null
            }
            val children = editor.childrenOf(line)
            val child = line.childCategory?.takeIf { category ->
                parent != null && category.parentCategoryId == parent.id &&
                    (editor.editingTransaction || current.transactionType == TransactionType.REFUND ||
                        children.any { it.id == category.id })
            }
            if (requiresCategory && !editor.editingTransaction && child == null && children.isNotEmpty()) {
                focusInvalidLine(line.id, subcategoryRequired = true)
                return null
            }
            ValidatedLine(amount, child?.id ?: parent?.id)
        }
    }

    private fun setTransactionType(type: TransactionType) {
        val current = _state.value
        if (current.bankDraftId != null || current.transactionType == type || current.lines.size > 1) return
        switchActiveAmount(TransactionField.AMOUNT)
        targetAccountId.value = null
        rateLookup?.cancel()
        _state.update {
            it.copy(
                transactionType = type,
                lines = listOf(TransactionLine(amount = it.amount)),
                rate = "",
                targetAmount = "",
                keepTargetAmount = false,
            )
        }
    }

    private fun selectAccount(selection: MutableStateFlow<Int?>, id: Int) {
        if (_state.value.bankDraftId != null || selection.value == id) return
        switchActiveAmount(TransactionField.AMOUNT)
        selection.value = id
        rateLookup?.cancel()
        _state.update { it.copy(rate = "", targetAmount = "", keepTargetAmount = false) }
        if (_state.value.transactionType == TransactionType.TRANSFER) loadTransferRate()
    }

    private fun loadTransferRate() {
        val sourceId = sourceAccountId.value ?: return
        val targetId = targetAccountId.value ?: return

        // Take one snapshot for the chosen accounts, including when opening a transfer draft.
        rateLookup = launchCatching {
            val source = accountDao.selectAccountById(sourceId).first()?.currency ?: return@launchCatching
            val target = accountDao.selectAccountById(targetId).first()?.currency ?: return@launchCatching
            if (source == target) return@launchCatching
            val rate = fxRateDao.getLatestFxRates().first()
                .firstOrNull { it.baseCcy == source && it.targetCcy == target }?.rate ?: BigDecimal.ONE
            _state.update { it.copy(rate = rate.toTransferRateString()).convertAmount() }
        }
    }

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

    private fun AddEditTransactionState.updateLine(change: (TransactionLine) -> TransactionLine) =
        copy(lines = lines.map { if (it.id == activeLineId) change(it) else it })

    private fun finishLine(): Boolean {
        calculateAmount()
        if (_state.value.calcOperand.isEmpty()) return true
        focusInvalidLine(_state.value.activeLineId)
        SnackbarManager.showMessage(AppText.enter_correct_amount)
        return false
    }

    private fun selectLine(id: Int): Boolean {
        if (id == _state.value.activeLineId) return true
        if (_state.value.lines.none { it.id == id } || !finishLine()) return false
        _state.update { it.copy(activeLineId = id) }
        return true
    }

    /** The second operand is temporary. Only a committed value may change the other two fields. */
    private fun AddEditTransactionState.withFieldText(value: String): AddEditTransactionState = when (activeField) {
        TransactionField.AMOUNT -> updateLine { it.copy(amount = value) }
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
        val rounded = current.calculationResult() ?: return
        if (!rounded.fitsIntegerLimit()) {
            // Keep both operands so the user can correct the expression before saving.
            SnackbarManager.showMessage(ResourceSnackbar(AppText.enter_correct_amount))
            return
        }
        val value = if (current.activeField == TransactionField.RATE) {
            rounded.toTransferRateString()
        } else {
            rounded.toAmountString()
        }
        _state.update { it.commitValue(value) }
    }
}
