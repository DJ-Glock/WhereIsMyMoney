package ru.glockapps.whereismymoney.screens.statistics

import androidx.annotation.StringRes
import ru.glockapps.whereismymoney.R.string as AppText

enum class StatisticsPeriodType(@param:StringRes val titleRes: Int) {
    MONTHLY(AppText.statistics_monthly),
    YEARLY(AppText.statistics_yearly),
    CUSTOM(AppText.statistics_custom),
}
