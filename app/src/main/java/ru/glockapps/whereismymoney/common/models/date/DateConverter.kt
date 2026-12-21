package ru.glockapps.whereismymoney.common.models.date

import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAccessor
import java.util.Locale

object DateConverter {
    private val DOTTED_DATE_FORMATTER = DateTimeFormatter.ofPattern("dd.MM.uuuu", Locale.ROOT)
    private val SLASHED_DATE_FORMATTER = DateTimeFormatter.ofPattern("dd/MM/uuuu", Locale.ROOT)

    val IS_24_HOURS_LOCALE: Boolean
        get() {
            val countryCode = Locale.getDefault().country
            return !COUNTRIES_12_HRS.contains(countryCode)
        }

    private val MONTH_YEAR_DATE_FORMATTER = DateTimeFormatter.ofPattern("LLLL, yyyy", Locale.ROOT)
    private val SPANISH_MONTH_YEAR_DATE_FORMATTER = DateTimeFormatter.ofPattern("LLLL 'de' yyyy", Locale.ROOT)

    private val TIME_FORMATTER: DateTimeFormatter
        get() {
            val pattern = if (IS_24_HOURS_LOCALE) {
                "HH:mm"
            } else {
                "hh:mm a"
            }

            return DateTimeFormatter.ofPattern(pattern, Locale.getDefault())
        }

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

    fun formatShortTime(temporalAccessor: TemporalAccessor): String = TIME_FORMATTER.format(temporalAccessor)

    private val COUNTRIES_12_HRS = listOf(
        "AU", "BD", "CA", "CO", "EG", "SV",
        "HN", "IN", "IE", "JO", "MY", "MX",
        "NZ", "NI", "PK", "PH", "SA", "US",
    )
}
