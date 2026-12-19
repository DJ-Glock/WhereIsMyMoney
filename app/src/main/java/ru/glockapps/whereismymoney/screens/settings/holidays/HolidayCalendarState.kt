package ru.glockapps.whereismymoney.screens.settings.holidays

import ru.glockapps.whereismymoney.model.database.entities.Holiday
import java.time.LocalDate

data class HolidayDraft(
    val countryCode: String? = null,
    val date: LocalDate? = null,
    val isHoliday: Boolean = true,
)

data class HolidayCalendarState(
    val holidays: List<Holiday> = emptyList(),
    val usedCountryCodes: Set<String> = emptySet(),
    val draft: HolidayDraft? = null,
    val pendingDeletion: Holiday? = null,
    val hidePastHolidays: Boolean = true,
)
