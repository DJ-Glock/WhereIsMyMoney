package ru.glockapps.whereismymoney.screens.scheduled

import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import ru.glockapps.whereismymoney.common.ext.getNextWorkingDate
import ru.glockapps.whereismymoney.common.ext.getPreviousWorkingDate
import ru.glockapps.whereismymoney.common.ext.isWeekend
import ru.glockapps.whereismymoney.common.ext.round
import ru.glockapps.whereismymoney.common.snackbar.SnackbarManager
import ru.glockapps.whereismymoney.main.WhereIsMyMoneyViewModel
import ru.glockapps.whereismymoney.model.database.AppDatabase
import ru.glockapps.whereismymoney.model.database.entities.Account
import ru.glockapps.whereismymoney.model.database.entities.ScheduledTransaction
import ru.glockapps.whereismymoney.model.database.entities.Settings
import ru.glockapps.whereismymoney.model.database.entities.Transaction
import ru.glockapps.whereismymoney.model.enums.transaction.HolidayStrategy
import ru.glockapps.whereismymoney.model.enums.transaction.IntervalType
import ru.glockapps.whereismymoney.model.enums.transaction.TransactionType
import java.time.LocalDateTime
import java.time.LocalTime
import javax.inject.Inject
import ru.glockapps.whereismymoney.R.string as AppText

@HiltViewModel
class ScheduledViewModel @Inject constructor(appDatabase: AppDatabase) : WhereIsMyMoneyViewModel(appDatabase) {

    private val accountDao = appDatabase.accountDao()
    private val categoryDao = appDatabase.categoryDao()
    private val transactionDao = appDatabase.transactionDao()
    private val scheduledTransactionDao = appDatabase.scheduledTransactionDao()
    private val fxRateDao = appDatabase.fxRateDao()
    private val settingsDao = appDatabase.settingsDao()

    private val accounts = accountDao.selectAllAccounts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    private val categories = categoryDao.selectAllCategories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val transactions = scheduledTransactionDao.selectAllTransactions()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val fxRates = fxRateDao.getLatestFxRates()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    private val settings = settingsDao.selectSettings()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), Settings())

    private val _state = MutableStateFlow(ScheduledState())
    private val stateOne = combine(
        _state,
        accounts,
        categories,
        transactions,
        fxRates
    ) { state, accounts, categories, transactions, fxRates ->
        state.copy(accounts = accounts, categories = categories, transactions = transactions, fxRates = fxRates)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ScheduledState())

    val state = combine(stateOne, settings) { state, settings ->
        state.copy(settings = settings)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ScheduledState())

    fun onEvent(event: ScheduledEvent) {
        when (event) {
            is ScheduledEvent.CloseTransactionContextMenu -> {
                _state.update { it.copy(showingContextMenu = false) }
            }

            is ScheduledEvent.OpenTransactionContextMenu -> {
                _state.update { it.copy(showingContextMenu = true, selectedTransaction = event.transaction) }
            }

            is ScheduledEvent.RemoveTransaction -> {
                _state.update { it.copy(removingTransaction = true, selectedTransaction = event.scheduledTransaction) }
            }

            is ScheduledEvent.RemoveTransactionCancelled -> {
                _state.update { it.copy(removingTransaction = false, selectedTransaction = null) }
            }

            is ScheduledEvent.RemoveTransactionConfirmed -> {
                _state.update { it.copy(removingTransaction = false, selectedTransaction = null) }

                val transaction = event.scheduledTransaction
                launchCatching { scheduledTransactionDao.delete(transaction) }
            }

            is ScheduledEvent.SkipTransaction -> {
                _state.update { it.copy(showingContextMenu = false) }
                val scheduledTransaction = event.scheduledTransaction

                launchOnce(scheduledTransaction.id) {
                    scheduledTransactionDao.update(nextOccurrence(scheduledTransaction))
                }
            }

            is ScheduledEvent.AddTransaction -> {
                // Menu stayed open before, so every further tap executed the same transaction again
                _state.update { it.copy(showingContextMenu = false) }
                val scheduledTransaction = event.scheduledTransaction
                val creationTime = LocalDateTime.of(scheduledTransaction.realNextDate, LocalTime.now())

                // Same scheduled transaction can't be executed again until it is moved to its next date
                launchOnce(scheduledTransaction.id) {
                    val sourceAccount = accountDao.selectAccountByIdOnce(scheduledTransaction.accountId)
                    var newSourceAccount: Account
                    val amount = scheduledTransaction.sourceAmount
                    when (scheduledTransaction.type) {
                        TransactionType.INCOME -> {
                            val newBalance = (sourceAccount.balance + amount).round(2)
                            newSourceAccount = sourceAccount.copy(balance = newBalance)
                        }

                        else -> {
                            val newBalance = (sourceAccount.balance - amount).round(2)
                            newSourceAccount = sourceAccount.copy(balance = newBalance)
                        }
                    }

                    accountDao.update(newSourceAccount)

                    if (scheduledTransaction.type == TransactionType.TRANSFER && scheduledTransaction.targetAccountId != null) {
                        val targetAccount = accountDao.selectAccountByIdOnce(scheduledTransaction.targetAccountId)
                        val targetAmount = when (sourceAccount.currency == targetAccount.currency) {
                            true -> amount
                            false -> scheduledTransaction.targetAmount ?: 0.0
                        }

                        val newBalance = (targetAccount.balance + targetAmount).round(2)
                        val newTargetAccount = targetAccount.copy(balance = newBalance.round(2))
                        accountDao.update(newTargetAccount)
                    }

                    val transaction = Transaction(
                        accountId = scheduledTransaction.accountId,
                        categoryId = scheduledTransaction.categoryId,
                        targetAccountId = scheduledTransaction.targetAccountId,
                        type = scheduledTransaction.type,
                        sourceAmount = scheduledTransaction.sourceAmount,
                        sourceCurrency = scheduledTransaction.sourceCurrency,
                        targetAmount = scheduledTransaction.targetAmount,
                        targetCurrency = scheduledTransaction.targetCurrency,
                        fxRate = scheduledTransaction.fxRate,
                        creationDate = scheduledTransaction.realNextDate,
                        creationTime = creationTime,
                        comment = scheduledTransaction.comment
                    )

                    transactionDao.insert(transaction)

                    if (scheduledTransaction.count == 1) {
                        // Remove last occurrence
                        scheduledTransactionDao.delete(scheduledTransaction)
                    } else {
                        scheduledTransactionDao.update(nextOccurrence(scheduledTransaction))
                    }

                    SnackbarManager.showMessage(AppText.scheduled_transaction_added)
                }
            }
        }
    }

    /** The same scheduled transaction moved to its next date */
    private fun nextOccurrence(scheduledTransaction: ScheduledTransaction): ScheduledTransaction {
        val timeToAdd = scheduledTransaction.interval.toLong()
        val plannedNextDate = when (scheduledTransaction.intervalType) {
            IntervalType.DAY -> scheduledTransaction.plannedNextDate.plusDays(timeToAdd)
            IntervalType.WEEK -> scheduledTransaction.plannedNextDate.plusWeeks(timeToAdd)
            IntervalType.MONTH -> scheduledTransaction.plannedNextDate.plusMonths(timeToAdd)
            IntervalType.YEAR -> scheduledTransaction.plannedNextDate.plusYears(timeToAdd)
        }

        val realNextDate = when (plannedNextDate.isWeekend()) {
            true -> when (scheduledTransaction.holidayStrategy) {
                HolidayStrategy.PREVIOUS_WORKING_DAY -> plannedNextDate.getPreviousWorkingDate()
                HolidayStrategy.NEXT_WORKING_DAY -> plannedNextDate.getNextWorkingDate()
                else -> plannedNextDate
            }

            else -> plannedNextDate
        }

        val newCount = if (scheduledTransaction.count > 1) scheduledTransaction.count - 1 else 0
        return scheduledTransaction.copy(
            plannedNextDate = plannedNextDate,
            realNextDate = realNextDate,
            count = newCount
        )
    }
}
