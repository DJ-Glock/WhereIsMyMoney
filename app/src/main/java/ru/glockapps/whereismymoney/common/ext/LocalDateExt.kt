package ru.glockapps.whereismymoney.common.ext

import java.time.DayOfWeek
import java.time.LocalDate

fun LocalDate.getStartOfMonth(): LocalDate =
    this.withDayOfMonth(1)

fun LocalDate.getEndOfMonth(): LocalDate =
    this.plusMonths(1).withDayOfMonth(1).minusDays(1)

fun LocalDate.isWeekend(): Boolean =
    listOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY).contains(this.dayOfWeek)

fun LocalDate.getPreviousWorkingDate(): LocalDate =
    when (this.dayOfWeek) {
        DayOfWeek.SATURDAY -> this.minusDays(1)
        DayOfWeek.SUNDAY -> this.minusDays(2)
        else -> this
    }

fun LocalDate.getNextWorkingDate(): LocalDate =
    when (this.dayOfWeek) {
        DayOfWeek.SATURDAY -> this.plusDays(2)
        DayOfWeek.SUNDAY -> this.plusDays(1)
        else -> this
    }
