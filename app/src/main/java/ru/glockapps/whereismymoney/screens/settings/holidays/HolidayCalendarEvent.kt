package ru.glockapps.whereismymoney.screens.settings.holidays

import ru.glockapps.whereismymoney.model.database.entities.Holiday
import java.time.LocalDate

sealed interface HolidayCalendarEvent {
    data class SetHidePastHolidays(val hide: Boolean) : HolidayCalendarEvent
    data class ApplyCountryFilter(val selectedCodes: Set<String>) : HolidayCalendarEvent
    data object Add : HolidayCalendarEvent
    data class SetCountry(val countryCode: String?) : HolidayCalendarEvent
    data class SetDate(val date: LocalDate) : HolidayCalendarEvent
    data class SetHoliday(val isHoliday: Boolean) : HolidayCalendarEvent
    data object Save : HolidayCalendarEvent
    data object Cancel : HolidayCalendarEvent
    data class RequestDeletion(val holiday: Holiday) : HolidayCalendarEvent
    data object ConfirmDeletion : HolidayCalendarEvent
    data object CancelDeletion : HolidayCalendarEvent

    data object OpenImport : HolidayCalendarEvent
    data class SetImportCountry(val code: String?) : HolidayCalendarEvent
    data class SetImportYear(val year: Int) : HolidayCalendarEvent
    data object Download : HolidayCalendarEvent
    data class ExcludeHoliday(val holiday: Holiday) : HolidayCalendarEvent
    data object CancelImport : HolidayCalendarEvent
    data object SaveImport : HolidayCalendarEvent
}
