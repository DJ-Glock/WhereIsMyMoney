package ru.glockapps.whereismymoney.screens.settings.holidays

import ru.glockapps.whereismymoney.model.database.entities.Holiday
import java.time.LocalDate

data class HolidayDraft(
    val countryCode: String? = null,
    val date: LocalDate? = null,
    val isHoliday: Boolean = true,
)

data class HolidayImportState(
    val currentYear: Int = LocalDate.now().year,
    val year: Int = currentYear,
    val countryCode: String? = null,
    val preview: List<Holiday>? = null,
    val busy: Boolean = false,
    val error: Int? = null,
) {
    val years: IntRange get() = (currentYear - 1)..(currentYear + 2)
}

data class HolidayCalendarState(
    val holidays: List<Holiday> = emptyList(),
    val filterCountryCodes: Set<String> = emptySet(),
    val selectedCountryCodes: Set<String> = emptySet(),
    val usedCountryCodes: Set<String> = emptySet(),
    val draft: HolidayDraft? = null,
    val pendingDeletion: Holiday? = null,
    val hidePastHolidays: Boolean = true,
    val importState: HolidayImportState? = null,
)
