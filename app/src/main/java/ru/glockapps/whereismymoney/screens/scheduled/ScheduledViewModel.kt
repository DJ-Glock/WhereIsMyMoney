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
import ru.glockapps.whereismymoney.common.snackbar.SnackbarManager
import ru.glockapps.whereismymoney.main.WhereIsMyMoneyViewModel
import ru.glockapps.whereismymoney.model.database.AppDatabase
import ru.glockapps.whereismymoney.model.database.entities.ScheduledTransaction
import ru.glockapps.whereismymoney.model.database.entities.Transaction
import ru.glockapps.whereismymoney.model.enums.transaction.HolidayStrategy
import ru.glockapps.whereismymoney.model.enums.transaction.IntervalType
import java.time.LocalDateTime
import java.time.LocalTime
import javax.inject.Inject
import ru.glockapps.whereismymoney.R.string as AppText

@HiltViewModel
class ScheduledViewModel @Inject constructor(appDatabase: AppDatabase) : WhereIsMyMoneyViewModel() {

    private val accountDao = appDatabase.accountDao()
    private val categoryDao = appDatabase.categoryDao()
    private val transactionDao = appDatabase.transactionDao()
    private val scheduledTransactionDao = appDatabase.scheduledTransactionDao()

    private val accounts = accountDao.selectAllAccounts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    private val categories = categoryDao.selectAllCategories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val transactions = scheduledTransactionDao.selectAllTransactions()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _state = MutableStateFlow(ScheduledState())
    val state = combine(
        _state,
        accounts,
        categories,
        transactions
    ) { state, accounts, categories, transactions ->
        state.copy(accounts = accounts, categories = categories, transactions = transactions)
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
                scheduleNextTransaction(event.scheduledTransaction)
            }

            is ScheduledEvent.AddTransaction -> {
                val scheduledTransaction = event.scheduledTransaction
                val creationTime = LocalDateTime.of(scheduledTransaction.realNextDate, LocalTime.now())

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

                launchCatching { transactionDao.insert(transaction) }
                SnackbarManager.showMessage(AppText.scheduled_transaction_added)

                if (scheduledTransaction.count == 1) {
                    // Remove last occurrence
                    launchCatching { scheduledTransactionDao.delete(scheduledTransaction) }
                } else {
                    scheduleNextTransaction(scheduledTransaction)
                }
            }
        }
    }

    private fun scheduleNextTransaction(scheduledTransaction: ScheduledTransaction) {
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
        val newScheduledTransaction = scheduledTransaction.copy(
            plannedNextDate = plannedNextDate,
            realNextDate = realNextDate,
            count = newCount
        )

        launchCatching { scheduledTransactionDao.update(newScheduledTransaction) }
    }
}
