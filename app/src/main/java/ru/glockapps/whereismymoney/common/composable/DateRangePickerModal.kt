package ru.glockapps.whereismymoney.common.composable

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DatePickerFormatter
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.DisplayMode
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import ru.glockapps.whereismymoney.common.models.date.DateConverter
import ru.glockapps.whereismymoney.common.theme.Typography
import ru.glockapps.whereismymoney.common.theme.WhereIsMyMoneyTheme
import java.text.SimpleDateFormat
import java.time.Instant
import java.util.Locale
import ru.glockapps.whereismymoney.R.string as AppText

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateRangePickerModal(
    initialRange: Pair<Long?, Long?>,
    onDateRangeSelected: (Pair<Long?, Long?>) -> Unit,
    onDismiss: () -> Unit,
) {
    val dateRangePickerState = rememberDateRangePickerState(
        initialSelectedStartDateMillis = initialRange.first,
        initialSelectedEndDateMillis = initialRange.second,
    )

    DatePickerDialog(
        modifier = Modifier.fillMaxWidth(),
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    onDateRangeSelected(
                        Pair(
                            dateRangePickerState.selectedStartDateMillis,
                            dateRangePickerState.selectedEndDateMillis,
                        ),
                    )
                    onDismiss()
                },
            ) {
                Text(stringResource(AppText.ok))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(AppText.cancel))
            }
        },
    ) {
        DateRangePicker(
            state = dateRangePickerState,
            title = {
                Text(
                    text = stringResource(AppText.chooseDatePeriod),
                    modifier = Modifier.padding(16.dp),
                )
            },
            headline = {
                // TODO: this should be reworked
                val dateFormat = (DateConverter.SHORT_DATE_FORMATTER as SimpleDateFormat).toLocalizedPattern()
                DateRangePickerHeadline(
                    selectedStartDateMillis = dateRangePickerState.selectedStartDateMillis,
                    selectedEndDateMillis = dateRangePickerState.selectedEndDateMillis,
                    displayMode = dateRangePickerState.displayMode,
                    dateFormatter = DatePickerDefaults.dateFormatter(
                        selectedDateSkeleton = dateFormat,
                    ),
                    modifier = Modifier.padding(16.dp),
                )
            },
            showModeToggle = true,
            modifier = Modifier
                .fillMaxWidth()
                .height(500.dp),
        )
    }
}

/* Taken from DateRangePickerDefaults.DateRangePickerHeadline */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateRangePickerHeadline(
    @Suppress("AutoBoxing") selectedStartDateMillis: Long?,
    @Suppress("AutoBoxing") selectedEndDateMillis: Long?,
    displayMode: DisplayMode,
    dateFormatter: DatePickerFormatter,
    modifier: Modifier = Modifier,
) {
    val startDateText = stringResource(AppText.dateRangePickerStartHeadline)
    val endDateText = stringResource(AppText.DateRangePickerEndHeadline)
    DateRangePickerHeadline(
        selectedStartDateMillis = selectedStartDateMillis,
        selectedEndDateMillis = selectedEndDateMillis,
        displayMode = displayMode,
        dateFormatter = dateFormatter,
        modifier = modifier,
        startDateText = startDateText,
        endDateText = endDateText,
        startDatePlaceholder = { Text(text = startDateText, style = Typography.titleMedium) },
        endDatePlaceholder = { Text(text = endDateText, style = Typography.titleMedium) },
        datesDelimiter = { Text(text = "-", style = Typography.titleMedium) },
    )
}

/* Taken from DateRangePickerDefaults.DateRangePickerHeadline */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateRangePickerHeadline(
    selectedStartDateMillis: Long?,
    selectedEndDateMillis: Long?,
    displayMode: DisplayMode,
    dateFormatter: DatePickerFormatter,
    modifier: Modifier,
    startDateText: String,
    endDateText: String,
    startDatePlaceholder: @Composable () -> Unit,
    endDatePlaceholder: @Composable () -> Unit,
    datesDelimiter: @Composable () -> Unit,
) {
    val defaultLocale = Locale.getDefault()
    val formatterStartDate =
        dateFormatter.formatDate(dateMillis = selectedStartDateMillis, locale = defaultLocale)

    val formatterEndDate =
        dateFormatter.formatDate(dateMillis = selectedEndDateMillis, locale = defaultLocale)

    val verboseStartDateDescription =
        dateFormatter.formatDate(
            dateMillis = selectedStartDateMillis,
            locale = defaultLocale,
            forContentDescription = true,
        )
            ?: when (displayMode) {
                DisplayMode.Picker -> stringResource(AppText.datePickerNoSelectionDescription)
                DisplayMode.Input -> stringResource(AppText.dateInputNoInputDescription)
                else -> ""
            }

    val verboseEndDateDescription =
        dateFormatter.formatDate(
            dateMillis = selectedEndDateMillis,
            locale = defaultLocale,
            forContentDescription = true,
        )
            ?: when (displayMode) {
                DisplayMode.Picker -> stringResource(AppText.datePickerNoSelectionDescription)
                DisplayMode.Input -> stringResource(AppText.dateInputNoInputDescription)
                else -> ""
            }

    val startHeadlineDescription = "$startDateText: $verboseStartDateDescription"
    val endHeadlineDescription = "$endDateText: $verboseEndDateDescription"

    Row(
        modifier =
        modifier.clearAndSetSemantics {
            liveRegion = LiveRegionMode.Polite
            contentDescription = "$startHeadlineDescription, $endHeadlineDescription"
        },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (formatterStartDate != null) {
            Text(text = formatterStartDate, style = Typography.titleMedium)
        } else {
            startDatePlaceholder()
        }
        datesDelimiter()
        if (formatterEndDate != null) {
            Text(text = formatterEndDate, style = Typography.titleMedium)
        } else {
            endDatePlaceholder()
        }
    }
}

@Preview(showBackground = true)
@Composable
fun DateRangePickerModalPreview() {
    WhereIsMyMoneyTheme {
        DateRangePickerModal(
            initialRange = Pair(
                Instant.now().minusSeconds(60 * 60 * 24).toEpochMilli(),
                Instant.now().toEpochMilli(),
            ),
            onDateRangeSelected = { },
            onDismiss = { },
        )
    }
}
