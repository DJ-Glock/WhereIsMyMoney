package ru.glockapps.whereismymoney.common.models.date

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.util.Locale

class DateConverterTest {
    private val date = LocalDate.of(2026, 3, 5)

    @Test
    fun `German Russian and Ukrainian dates use two digit days and months`() {
        for (tag in listOf("de-DE", "ru-RU", "uk-UA")) {
            assertEquals(tag, "05.03.2026", DateConverter.formatShortDate(date, Locale.forLanguageTag(tag)))
        }
    }

    @Test
    fun `Spanish dates and month headings follow the app language across regions`() {
        for (tag in listOf("es", "es-ES", "es-MX", "es-419")) {
            val locale = Locale.forLanguageTag(tag)
            assertEquals(tag, "05/03/2026", DateConverter.formatShortDate(date, locale))
            assertEquals(tag, "Marzo de 2026", DateConverter.formatToMonthAndYear(date, locale))
        }
    }

    @Test
    fun `month headings use the same locale as the displayed date`() {
        assertEquals("März, 2026", DateConverter.formatToMonthAndYear(date, Locale.GERMANY))
        assertEquals("Март, 2026", DateConverter.formatToMonthAndYear(date, Locale.forLanguageTag("ru-RU")))
        assertEquals("Березень, 2026", DateConverter.formatToMonthAndYear(date, Locale.forLanguageTag("uk-UA")))
        assertEquals("March, 2026", DateConverter.formatToMonthAndYear(date, Locale.US))
    }

    @Test
    fun `English and unsupported languages keep the ISO date format`() {
        for (locale in listOf(Locale.US, Locale.UK, Locale.FRENCH)) {
            assertEquals("2026-03-05", DateConverter.formatShortDate(date, locale))
        }
    }
}
