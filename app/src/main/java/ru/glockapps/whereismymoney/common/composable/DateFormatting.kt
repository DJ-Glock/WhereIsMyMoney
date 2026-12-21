package ru.glockapps.whereismymoney.common.composable

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import ru.glockapps.whereismymoney.common.models.date.DateConverter
import java.time.temporal.TemporalAccessor
import java.util.Locale
import ru.glockapps.whereismymoney.R.string as AppText

@Composable
@ReadOnlyComposable
internal fun dateLocale(): Locale {
    val locale = LocalConfiguration.current.locales[0]
    val language = stringResource(AppText.app_language)
    return if (locale.language == language) locale else Locale.forLanguageTag(language)
}

@Composable
@ReadOnlyComposable
internal fun formatShortDate(date: TemporalAccessor): String = DateConverter.formatShortDate(date, dateLocale())

@Composable
@ReadOnlyComposable
internal fun formatToMonthAndYear(date: TemporalAccessor): String =
    DateConverter.formatToMonthAndYear(date, dateLocale())
