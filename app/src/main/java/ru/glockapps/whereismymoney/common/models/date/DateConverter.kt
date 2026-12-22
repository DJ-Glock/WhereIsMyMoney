package ru.glockapps.whereismymoney.common.models.date

import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAccessor
import java.util.Locale

object DateConverter {
    private val DOTTED_DATE_FORMATTER = DateTimeFormatter.ofPattern("dd.MM.uuuu", Locale.ROOT)
    private val SLASHED_DATE_FORMATTER = DateTimeFormatter.ofPattern("dd/MM/uuuu", Locale.ROOT)

    val IS_24_HOURS_LOCALE: Boolean
        get() = Locale.getDefault().country !in COUNTRIES_12_HRS

    private val MONTH_YEAR_DATE_FORMATTER = DateTimeFormatter.ofPattern("LLLL, yyyy", Locale.ROOT)
    private val SPANISH_MONTH_YEAR_DATE_FORMATTER = DateTimeFormatter.ofPattern("LLLL 'de' yyyy", Locale.ROOT)

    private val TIME_24 = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)
    private val TIME_12 = DateTimeFormatter.ofPattern("hh:mm a", Locale.ROOT)

    fun formatShortDate(temporalAccessor: TemporalAccessor, locale: Locale = Locale.getDefault()): String {
        val formatter = when (locale.language) {
            "de", "ru", "uk" -> DOTTED_DATE_FORMATTER
            "es" -> SLASHED_DATE_FORMATTER
            else -> DateTimeFormatter.ISO_LOCAL_DATE
        }
        return formatter.format(temporalAccessor)
    }

    fun formatToMonthAndYear(temporalAccessor: TemporalAccessor, locale: Locale = Locale.getDefault()): String {
        val formatter = if (locale.language == "es") SPANISH_MONTH_YEAR_DATE_FORMATTER else MONTH_YEAR_DATE_FORMATTER
        return formatter.withLocale(locale).format(temporalAccessor).replaceFirstChar { it.titlecase(locale) }
    }

    fun formatShortTime(temporalAccessor: TemporalAccessor, locale: Locale = Locale.getDefault()): String {
        val formatter = if (locale.country in COUNTRIES_12_HRS) TIME_12 else TIME_24
        return formatter.withLocale(locale).format(temporalAccessor)
    }

    private val COUNTRIES_12_HRS = listOf(
        "AU", "BD", "CA", "CO", "EG", "SV",
        "HN", "IN", "IE", "JO", "MY", "MX",
        "NZ", "NI", "PK", "PH", "SA", "US",
    )
}
