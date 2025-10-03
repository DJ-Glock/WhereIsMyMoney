package ru.glockapps.whereismymoney.common.models.date

import android.icu.util.Calendar
import android.icu.util.TimeZone
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale

object DateConverter {
    val dateFormatShort: DateTimeFormatter
        get() = DateTimeFormatter.ISO_LOCAL_DATE

    val dateFormatTime: DateTimeFormatter
        get() {
            val locale = Locale.getDefault()
            val countryCode = locale.country
            val pattern = if (COUNTRIES_12_HRS.contains(countryCode)) {
                "hh:mm a"
            } else {
                "HH:mm"
            }

            return DateTimeFormatter.ofPattern(pattern, locale)
        }

    fun setStartOfDay(inputDate: Date): Date {
        val calendar = Calendar.getInstance(TimeZone.getDefault())
        calendar.time = inputDate
        calendar.set(Calendar.HOUR_OF_DAY, 0)
        calendar.set(Calendar.MINUTE, 0)
        calendar.set(Calendar.SECOND, 0)
        calendar.set(Calendar.MILLISECOND, 1)
        return calendar.time
    }

    fun setEndOfDay(inputDate: Date): Date {
        val calendar = Calendar.getInstance(TimeZone.getDefault())
        calendar.time = inputDate
        calendar.set(Calendar.HOUR_OF_DAY, 23)
        calendar.set(Calendar.MINUTE, 59)
        calendar.set(Calendar.SECOND, 59)
        calendar.set(Calendar.MILLISECOND, 999)
        return calendar.time
    }

    private val COUNTRIES_12_HRS = listOf(
        "AU", "BD", "CA", "CO", "EG", "SV",
        "HN", "IN", "IE", "JO", "MY", "MX",
        "NZ", "NI", "PK", "PH", "SA", "US",
    )
}
