package ru.glockapps.whereismymoney.screens.statistics

import java.time.LocalDate

sealed interface StatisticsEvent {
    data object PreviousPeriod : StatisticsEvent
    data object NextPeriod : StatisticsEvent
    data object SwitchCategoryType : StatisticsEvent
    data class SetPeriodType(val periodType: StatisticsPeriodType) : StatisticsEvent

    /** Switches to [StatisticsPeriodType.CUSTOM] with the period chosen in the date picker */
    data class SetCustomPeriod(val dateFrom: LocalDate, val dateTo: LocalDate) : StatisticsEvent

    /**
     * Categories of the current type and accounts selected in the filter; the rest of them are hidden.
     * [selectedAccountIds] = null keeps the account filter as it is.
     */
    data class ApplyFilter(
        val selectedCategoryIds: Set<Int>,
        val selectedAccountIds: Set<Int>? = null,
    ) : StatisticsEvent
}
