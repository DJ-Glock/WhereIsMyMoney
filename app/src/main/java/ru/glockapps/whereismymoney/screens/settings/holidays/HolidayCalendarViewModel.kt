package ru.glockapps.whereismymoney.screens.settings.holidays

import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import ru.glockapps.whereismymoney.common.snackbar.SnackbarManager
import ru.glockapps.whereismymoney.main.WhereIsMyMoneyViewModel
import ru.glockapps.whereismymoney.model.database.AppDatabase
import ru.glockapps.whereismymoney.model.database.entities.Holiday
import javax.inject.Inject
import ru.glockapps.whereismymoney.R.string as AppText

@HiltViewModel
class HolidayCalendarViewModel @Inject constructor(appDatabase: AppDatabase) : WhereIsMyMoneyViewModel(appDatabase) {
    private val holidayDao = appDatabase.holidayDao()
    private val draft = MutableStateFlow<HolidayDraft?>(null)
    private val pendingDeletion = MutableStateFlow<Holiday?>(null)

    val state = combine(
        holidayDao.selectHolidays(),
        appDatabase.accountDao().selectUsedCountryCodes(),
        draft,
        pendingDeletion,
    ) { holidays, codes, draft, pendingDeletion ->
        HolidayCalendarState(holidays, codes.toSet(), draft, pendingDeletion)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HolidayCalendarState())

    fun onEvent(event: HolidayCalendarEvent) {
        when (event) {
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
