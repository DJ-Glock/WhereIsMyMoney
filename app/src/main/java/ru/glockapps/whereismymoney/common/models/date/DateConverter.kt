package ru.glockapps.whereismymoney.common.models.date

import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAccessor
import java.util.Locale

object DateConverter {
    val SHORT_DATE_FORMATTER: DateTimeFormatter
        get() = DateTimeFormatter.ISO_LOCAL_DATE

    val IS_24_HOURS_LOCALE: Boolean
        get() {
            val countryCode = Locale.getDefault().country
            return !COUNTRIES_12_HRS.contains(countryCode)
        }

    private val MONTH_YEAR_DATE_FORMATTER: DateTimeFormatter
        get() = DateTimeFormatter.ofPattern("LLLL, yyyy")

    private val TIME_FORMATTER: DateTimeFormatter
        get() {
            val pattern = if (IS_24_HOURS_LOCALE) {
                "HH:mm"
            } else {
                "hh:mm a"
            }

            return DateTimeFormatter.ofPattern(pattern, Locale.getDefault())
        }

    fun formatShortDate(temporalAccessor: TemporalAccessor): String =
        SHORT_DATE_FORMATTER.format(temporalAccessor)

    /** Returns Month, Year. For example: `July, 2025`. */
    fun formatToMonthAndYear(temporalAccessor: TemporalAccessor): String =
        MONTH_YEAR_DATE_FORMATTER.format(temporalAccessor).replaceFirstChar { it.titlecase() }

    fun formatShortTime(temporalAccessor: TemporalAccessor): String =
        TIME_FORMATTER.format(temporalAccessor)

    private val COUNTRIES_12_HRS = listOf(
        "AU", "BD", "CA", "CO", "EG", "SV",
        "HN", "IN", "IE", "JO", "MY", "MX",
        "NZ", "NI", "PK", "PH", "SA", "US",
    )
}
