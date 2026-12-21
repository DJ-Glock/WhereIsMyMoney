package ru.glockapps.whereismymoney.screens.scheduled

import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import ru.glockapps.whereismymoney.common.snackbar.SnackbarManager
import ru.glockapps.whereismymoney.main.WhereIsMyMoneyViewModel
import ru.glockapps.whereismymoney.model.database.AppDatabase
import ru.glockapps.whereismymoney.model.database.dao.Schedule
import ru.glockapps.whereismymoney.model.database.dao.applyToBalances
import ru.glockapps.whereismymoney.model.database.entities.HolidayCalendar
import ru.glockapps.whereismymoney.model.database.entities.ScheduledTransaction
import ru.glockapps.whereismymoney.model.database.entities.Settings
import ru.glockapps.whereismymoney.model.database.entities.Transaction
import ru.glockapps.whereismymoney.model.database.entities.effectiveDate
import ru.glockapps.whereismymoney.model.database.entities.isLastOccurrence
import ru.glockapps.whereismymoney.model.database.entities.nextOccurrence
import ru.glockapps.whereismymoney.model.database.entities.sumUpBalance
import ru.glockapps.whereismymoney.model.database.entities.transferRate
import ru.glockapps.whereismymoney.model.enums.settings.ScheduledViewMode
import ru.glockapps.whereismymoney.model.enums.transaction.TransactionType
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import javax.inject.Inject
import ru.glockapps.whereismymoney.R.string as AppText

@HiltViewModel
class ScheduledViewModel @Inject constructor(private val appDatabase: AppDatabase) :
    WhereIsMyMoneyViewModel(appDatabase) {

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

    private val schedule = scheduledTransactionDao.observeSchedule()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), Schedule())

    private val fxRates = fxRateDao.getLatestFxRates()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    private val settings = settingsDao.selectSettings()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), Settings())
    private val activeAccounts = accountDao.selectActiveAccountsWithGroups()
        .map { it.values.flatten() }

    private val _state = MutableStateFlow(ScheduledState())
    private val stateOne = combine(
        _state,
        accounts,
        categories,
        schedule,
        fxRates,
    ) { state, accounts, categories, schedule, fxRates ->
        state.copy(
            accounts = accounts,
            categories = categories,
            transactions = schedule.transactions,
            holidaysByAccount = schedule.holidaysByAccount,
            fxRates = fxRates,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ScheduledState())

    private val selectedDate = MutableStateFlow<LocalDate?>(null)
    private val monthlyState = combine(stateOne, settings, activeAccounts) { state, settings, activeAccounts ->
        val withSettings = state.copy(settings = settings)
        // Calendar and forecast count only active accounts that are not hidden
        val balance = activeAccounts.sumUpBalance(settings.defaultCurrency, withSettings.fxRates)
        val visibleAccountIds = activeAccounts.filterNot { it.hidden }.map { it.id }.toSet()
        withSettings.copy(
            calendar = scheduledMonth(
                transactions = withSettings.transactions.filter {
                    it.accountId in visibleAccountIds ||
                        (it.type == TransactionType.TRANSFER && it.targetAccountId in visibleAccountIds)
                },
                holidaysByAccount = withSettings.holidaysByAccount,
                month = withSettings.calendarMonth,
                balance = balance,
                signedAmount = { withSettings.visibleSignedAmount(it, visibleAccountIds) },
                balanceChange = { withSettings.visibleBalanceChange(it, visibleAccountIds) },
            ),
        )
    }

    // Selecting a cell only looks up the day, without rebuilding the forecast.
    val state = combine(monthlyState, selectedDate) { state, selection ->
        val date = selection?.takeIf { YearMonth.from(it) == state.calendarMonth }
            ?: state.today.takeIf { YearMonth.from(it) == state.calendarMonth }
            ?: state.calendarMonth.atDay(1)
        state.copy(selectedDate = date)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ScheduledState())

    fun onEvent(event: ScheduledEvent) {
        when (event) {
            is ScheduledEvent.SelectDate -> selectedDate.value = event.date

            ScheduledEvent.SwitchViewMode -> {
                val newMode = when (state.value.viewMode) {
                    ScheduledViewMode.LIST -> ScheduledViewMode.CALENDAR
                    ScheduledViewMode.CALENDAR -> ScheduledViewMode.LIST
                }
                launchCatching { settingsDao.updateScheduledViewMode(newMode) }
            }

            ScheduledEvent.RefreshDate -> _state.update {
                val today = LocalDate.now()
                it.copy(today = today, calendarMonth = maxOf(it.calendarMonth, YearMonth.from(today)))
            }

            ScheduledEvent.PreviousMonth -> _state.update {
                if (it.canShowPreviousMonth) it.copy(calendarMonth = it.calendarMonth.minusMonths(1)) else it
            }

            ScheduledEvent.NextMonth -> _state.update { it.copy(calendarMonth = it.calendarMonth.plusMonths(1)) }

            is ScheduledEvent.CloseTransactionContextMenu -> {
                _state.update { it.copy(showingContextMenu = false) }
            }

            is ScheduledEvent.OpenTransactionContextMenu -> {
                _state.update { it.copy(showingContextMenu = true, selectedTransaction = event.transaction) }
            }

            is ScheduledEvent.RemoveTransaction -> {
                _state.update {
                    it.copy(showingContextMenu = false, removingTransaction = true, selectedTransaction = event.scheduledTransaction)
                }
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
                if (!state.value.isNextOccurrence(scheduledTransaction)) return

                launchOnce(scheduledTransaction.id) {
                    appDatabase.withTransaction { moveToNextOccurrence(scheduledTransaction) }
                }
            }

            is ScheduledEvent.AddTransaction -> {
                // Menu stayed open before, so every further tap executed the same transaction again
                _state.update { it.copy(showingContextMenu = false) }
                val scheduledTransaction = event.scheduledTransaction
                if (!state.value.isNextOccurrence(scheduledTransaction)) return

                // Same scheduled transaction can't be executed again until it is moved to its next date
                launchOnce(scheduledTransaction.id) {
                    appDatabase.withTransaction {
                        val holidays = scheduledTransactionDao.holidayCalendar(scheduledTransaction.accountId)
                        val date = scheduledTransaction.effectiveDate(holidays)
                        val targetAmount = scheduledTransaction.targetAccountId
                            ?.takeIf { scheduledTransaction.type == TransactionType.TRANSFER }
                            ?.let { targetAccountId ->
                                val sourceAccount = accountDao.selectAccountByIdOnce(scheduledTransaction.accountId)
                                val targetAccount = accountDao.selectAccountByIdOnce(targetAccountId)
                                when (sourceAccount.currency == targetAccount.currency) {
                                    true -> scheduledTransaction.sourceAmount
                                    false -> scheduledTransaction.targetAmount ?: BigDecimal.ZERO
                                }
                            }
                            ?: scheduledTransaction.targetAmount

                        val transaction = Transaction(
                            accountId = scheduledTransaction.accountId,
                            categoryId = scheduledTransaction.categoryId,
                            targetAccountId = scheduledTransaction.targetAccountId,
                            type = scheduledTransaction.type,
                            sourceAmount = scheduledTransaction.sourceAmount,
                            sourceCurrency = scheduledTransaction.sourceCurrency,
                            targetAmount = targetAmount,
                            targetCurrency = scheduledTransaction.targetCurrency,
                            fxRate = scheduledTransaction.transferRate(),
                            creationDate = date,
                            creationTime = LocalDateTime.of(date, LocalTime.now()),
                            comment = scheduledTransaction.comment,
                        )

                        transactionDao.insert(transaction)
                        accountDao.applyToBalances(transaction)

                        moveToNextOccurrence(scheduledTransaction, holidays)
                    }

                    SnackbarManager.showMessage(AppText.scheduled_transaction_added)
                }
            }
        }
    }

    private suspend fun moveToNextOccurrence(
        scheduledTransaction: ScheduledTransaction,
        holidays: HolidayCalendar? = null,
    ) {
        if (scheduledTransaction.isLastOccurrence) {
            scheduledTransactionDao.delete(scheduledTransaction)
        } else {
            val dates = holidays ?: scheduledTransactionDao.holidayCalendar(scheduledTransaction.accountId)
            scheduledTransactionDao.update(scheduledTransaction.nextOccurrence(dates))
        }
    }
}
