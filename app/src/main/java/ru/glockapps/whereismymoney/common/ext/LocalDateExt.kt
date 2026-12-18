package ru.glockapps.whereismymoney.common.ext

import ru.glockapps.whereismymoney.model.database.entities.HolidayCalendar
import ru.glockapps.whereismymoney.model.enums.scheduled.NextDateType
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoField

fun LocalDate.getTomorrow(): LocalDate =
    this.plusDays(1)

fun LocalDate.getStartOfWeek(): LocalDate =
    this.with(ChronoField.DAY_OF_WEEK, 1)

fun LocalDate.getStartOfMonth(): LocalDate =
    this.withDayOfMonth(1)

fun LocalDate.getStartOfYear(): LocalDate =
    this.withDayOfYear(1)

fun LocalDate.getEndOfMonth(): LocalDate =
    this.plusMonths(1).withDayOfMonth(1).minusDays(1)

/** Explicit entries, including working weekends, override the normal week for the account's country. */
fun LocalDate.isHoliday(holidays: HolidayCalendar = emptyMap()): Boolean =
    holidays[this] ?: (dayOfWeek == DayOfWeek.SATURDAY || dayOfWeek == DayOfWeek.SUNDAY)

fun LocalDate.getPreviousWorkingDate(holidays: HolidayCalendar = emptyMap()): LocalDate {
    var date = this
    while (date.isHoliday(holidays)) date = date.minusDays(1)
    return date
}

fun LocalDate.getNextWorkingDate(holidays: HolidayCalendar = emptyMap()): LocalDate {
    var date = this
    while (date.isHoliday(holidays)) date = date.plusDays(1)
    return date
}

fun LocalDate.getNextDateType(): NextDateType {
    val today = LocalDate.now()
    val startOfNextWeek = today.plusWeeks(1).getStartOfWeek()
    val startOfWeekTwo = startOfNextWeek.plusWeeks(1)
    val startOfNextMonth = today.plusMonths(1).getStartOfMonth()
    val startOfMonthTwo = startOfNextMonth.plusMonths(1)
    val startOfNextYear = today.plusYears(1).getStartOfYear()
    val startOfYearTwo = startOfNextYear.plusYears(1).getStartOfYear()

    return when {
        this < today -> NextDateType.PREVIOUSLY
        this == today -> NextDateType.TODAY
        this == today.getTomorrow() -> NextDateType.TOMORROW
        (this > today.getTomorrow() && this < startOfNextWeek) -> NextDateType.THIS_WEEK
        (this >= startOfNextWeek && this < startOfWeekTwo) -> NextDateType.NEXT_WEEK
        (this >= startOfWeekTwo && this < startOfNextMonth) -> NextDateType.THIS_MONTH
        (this >= startOfNextMonth && this < startOfMonthTwo) -> NextDateType.NEXT_MONTH
        (this >= startOfMonthTwo && this < startOfNextYear) -> NextDateType.THIS_YEAR
        (this >= startOfNextYear && this < startOfYearTwo) -> NextDateType.NEXT_YEAR
        else -> NextDateType.LATER
    }
}
