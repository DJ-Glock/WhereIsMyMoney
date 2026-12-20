package ru.glockapps.whereismymoney.common.composable

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalConfiguration
import ru.glockapps.whereismymoney.common.models.date.DateConverter
import java.time.temporal.TemporalAccessor

@Composable
@ReadOnlyComposable
internal fun formatShortDate(date: TemporalAccessor): String =
    DateConverter.formatShortDate(date, LocalConfiguration.current.locales[0])

@Composable
@ReadOnlyComposable
internal fun formatToMonthAndYear(date: TemporalAccessor): String =
    DateConverter.formatToMonthAndYear(date, LocalConfiguration.current.locales[0])
