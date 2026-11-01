package ru.glockapps.whereismymoney.screens.statistics

sealed interface StatisticsEvent {
    data object PreviousPeriod : StatisticsEvent
    data object NextPeriod : StatisticsEvent
    data object SwitchCategoryType : StatisticsEvent
    data class SetPeriodType(val periodType: StatisticsPeriodType) : StatisticsEvent
}
