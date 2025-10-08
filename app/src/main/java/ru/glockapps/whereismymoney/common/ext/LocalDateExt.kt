package ru.glockapps.whereismymoney.common.ext

import java.time.LocalDate

fun LocalDate.getStartOfMonth(): LocalDate =
    this.withDayOfMonth(1)

fun LocalDate.getEndOfMonth(): LocalDate =
    this.plusMonths(1).withDayOfMonth(1).minusDays(1)
