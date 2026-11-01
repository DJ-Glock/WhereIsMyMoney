package ru.glockapps.whereismymoney.screens.statistics

sealed interface StatisticsEvent {
    data object PreviousMonth : StatisticsEvent
    data object NextMonth : StatisticsEvent
    data object SwitchCategoryType : StatisticsEvent
}
