package ru.glockapps.whereismymoney.screens.statistics

import java.time.LocalDate

sealed interface StatisticsEvent {
    data object PreviousPeriod : StatisticsEvent
    data object NextPeriod : StatisticsEvent
    data object SwitchCategoryType : StatisticsEvent
    data class SetPeriodType(val periodType: StatisticsPeriodType) : StatisticsEvent

    /** Switches to [StatisticsPeriodType.CUSTOM] with the period chosen in the date picker */
    data class SetCustomPeriod(val dateFrom: LocalDate, val dateTo: LocalDate) : StatisticsEvent

    /** Categories of the current type selected in the filter; the rest of them are hidden */
    data class ApplyCategoryFilter(val selectedCategoryIds: Set<Int>) : StatisticsEvent
}
