package ru.glockapps.whereismymoney.common.composable

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import ru.glockapps.whereismymoney.common.models.date.DateConverter.formatToMonthAndYear
import ru.glockapps.whereismymoney.common.theme.Typography
import java.time.LocalDate
import ru.glockapps.whereismymoney.R.drawable as AppIcon

/** Row with the selected month title and arrows to switch to the previous / next month */
@Composable
fun MonthSelector(
    selectedMonth: LocalDate,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
) {
    PeriodSelector(
        title = formatToMonthAndYear(selectedMonth),
        onPrevious = onPreviousMonth,
        onNext = onNextMonth,
    )
}

@Composable
fun PeriodSelector(
    title: String,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    previousEnabled: Boolean = true,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(color = colorScheme.primaryContainer),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onPrevious, enabled = previousEnabled) {
            Icon(
                painterResource(AppIcon.ic_btn_left),
                contentDescription = "",
                modifier = Modifier.size(30.dp),
                tint = if (previousEnabled) colorScheme.primary else colorScheme.primary.copy(alpha = 0.3f),
            )
        }

        Text(
            text = title,
            style = Typography.titleLarge,
            color = colorScheme.primary
        )

        IconButton(onClick = onNext) {
            Icon(
                painterResource(AppIcon.ic_btn_right),
                contentDescription = "",
                modifier = Modifier.size(30.dp),
                tint = colorScheme.primary
            )
        }
    }
}
