package ru.glockapps.whereismymoney.common.composable

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import ru.glockapps.whereismymoney.R
import ru.glockapps.whereismymoney.model.enums.transaction.IntervalType

@Composable
internal fun IntervalType.unitLabel(count: Int): String {
    val resource = when (this) {
        IntervalType.DAY -> R.plurals.interval_days
        IntervalType.WEEK -> R.plurals.interval_weeks
        IntervalType.MONTH -> R.plurals.interval_months
        IntervalType.YEAR -> R.plurals.interval_years
    }
    return pluralStringResource(resource, count)
}
