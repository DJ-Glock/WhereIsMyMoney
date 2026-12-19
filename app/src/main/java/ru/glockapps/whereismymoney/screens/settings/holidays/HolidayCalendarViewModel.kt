package ru.glockapps.whereismymoney.screens.settings.holidays

import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import ru.glockapps.whereismymoney.common.snackbar.SnackbarManager
import ru.glockapps.whereismymoney.main.WhereIsMyMoneyViewModel
import ru.glockapps.whereismymoney.model.database.AppDatabase
import ru.glockapps.whereismymoney.model.database.entities.Holiday
import java.time.LocalDate
import javax.inject.Inject
import ru.glockapps.whereismymoney.R.string as AppText

@HiltViewModel
class HolidayCalendarViewModel @Inject constructor(appDatabase: AppDatabase) : WhereIsMyMoneyViewModel(appDatabase) {
    private val holidayDao = appDatabase.holidayDao()
    private val settingsDao = appDatabase.settingsDao()
    private val currentDate = MutableStateFlow(LocalDate.now())
    private val draft = MutableStateFlow<HolidayDraft?>(null)
    private val pendingDeletion = MutableStateFlow<Holiday?>(null)

    // The screen collects this only while resumed, including after the device wakes up.
    suspend fun trackCurrentDate() {
        today.collect { currentDate.value = it }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val calendar = combine(settingsDao.selectSettings(), currentDate) { settings, date ->
        date.takeIf { settings.hidePastHolidays }
    }.distinctUntilChanged().flatMapLatest { fromDate ->
        holidayDao.selectHolidays(fromDate ?: LocalDate.MIN).map { holidays ->
            HolidayCalendarState(holidays = holidays, hidePastHolidays = fromDate != null)
        }
    }

    val state = combine(
        calendar,
        appDatabase.accountDao().selectUsedCountryCodes(),
        draft,
        pendingDeletion,
    ) { calendar, codes, draft, pendingDeletion ->
        calendar.copy(usedCountryCodes = codes.toSet(), draft = draft, pendingDeletion = pendingDeletion)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HolidayCalendarState())

    fun onEvent(event: HolidayCalendarEvent) {
        when (event) {
            is HolidayCalendarEvent.SetHidePastHolidays -> launchCatching {
                settingsDao.updateHidePastHolidays(event.hide)
            }
            HolidayCalendarEvent.Add -> draft.update { it ?: HolidayDraft() }
            is HolidayCalendarEvent.SetCountry -> draft.update { it?.copy(countryCode = event.countryCode) }
            is HolidayCalendarEvent.SetDate -> draft.update { it?.copy(date = event.date) }
            is HolidayCalendarEvent.SetHoliday -> draft.update { it?.copy(isHoliday = event.isHoliday) }
            HolidayCalendarEvent.Cancel -> draft.value = null
            HolidayCalendarEvent.Save -> save()
            is HolidayCalendarEvent.RequestDeletion -> pendingDeletion.value = event.holiday
            HolidayCalendarEvent.CancelDeletion -> pendingDeletion.value = null
            HolidayCalendarEvent.ConfirmDeletion -> {
                val holiday = pendingDeletion.value ?: return
                pendingDeletion.value = null
                launchCatching { holidayDao.delete(holiday) }
            }
        }
    }

    private fun save() {
        val current = draft.value ?: return
        val code = current.countryCode
        val date = current.date
        when {
            code.isNullOrBlank() -> SnackbarManager.showMessage(AppText.holiday_country_required)
            date == null -> SnackbarManager.showMessage(AppText.holiday_date_required)
            else -> launchOnce(HolidayCalendarEvent.Save) {
                if (holidayDao.insert(Holiday(code, date, isHoliday = current.isHoliday)) == -1L) {
                    SnackbarManager.showMessage(AppText.holiday_duplicate)
                } else {
                    draft.compareAndSet(current, null)
                }
            }
        }
    }
}
