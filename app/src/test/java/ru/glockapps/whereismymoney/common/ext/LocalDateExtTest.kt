package ru.glockapps.whereismymoney.common.ext

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.glockapps.whereismymoney.model.enums.scheduled.NextDateType
import java.time.LocalDate

class LocalDateExtTest {

    // 2025-07-14 is a Monday
    private val monday = LocalDate.of(2025, 7, 14)
    private val thursday = LocalDate.of(2025, 7, 17)
    private val friday = LocalDate.of(2025, 7, 18)
    private val saturday = LocalDate.of(2025, 7, 19)
    private val sunday = LocalDate.of(2025, 7, 20)
    private val nextMonday = LocalDate.of(2025, 7, 21)

    @Test
    fun `month and year boundaries`() {
        assertEquals(LocalDate.of(2024, 2, 1), LocalDate.of(2024, 2, 15).getStartOfMonth())
        assertEquals(LocalDate.of(2024, 2, 29), LocalDate.of(2024, 2, 15).getEndOfMonth())
        assertEquals(LocalDate.of(2023, 2, 28), LocalDate.of(2023, 2, 10).getEndOfMonth())
        assertEquals(LocalDate.of(2025, 12, 31), LocalDate.of(2025, 12, 31).getEndOfMonth())
        assertEquals(LocalDate.of(2025, 1, 1), LocalDate.of(2025, 7, 14).getStartOfYear())
    }

    @Test
    fun `week starts on Monday`() {
        assertEquals(monday, thursday.getStartOfWeek())
        assertEquals(monday, monday.getStartOfWeek())
        assertEquals(monday, sunday.getStartOfWeek())
    }

    @Test
    fun `weekend detection`() {
        assertTrue(saturday.isHoliday())
        assertTrue(sunday.isHoliday())
        assertFalse(friday.isHoliday())
        assertFalse(monday.isHoliday())
    }

    @Test
    fun `consecutive holidays on both sides of a weekend are skipped`() {
        val holidays = mapOf(friday to true, nextMonday to true, nextMonday.plusDays(1) to true)
        assertTrue(friday.isHoliday(holidays))
        assertTrue(sunday.isHoliday(holidays))
        assertFalse(thursday.isHoliday(holidays))
        assertEquals(thursday, nextMonday.plusDays(1).getPreviousWorkingDate(holidays))
        assertEquals(nextMonday.plusDays(2), friday.getNextWorkingDate(holidays))
        assertEquals(thursday, thursday.getNextWorkingDate(holidays))
    }

    @Test
    fun `working weekends override the week in both directions`() {
        val calendar = mapOf(friday to true, saturday to false, sunday to false, nextMonday to true)
        assertFalse(saturday.isHoliday(calendar))
        assertFalse(sunday.isHoliday(calendar))
        assertEquals(saturday, friday.getNextWorkingDate(calendar))
        assertEquals(sunday, nextMonday.getPreviousWorkingDate(calendar))
        assertEquals(saturday, saturday.getPreviousWorkingDate(calendar))
        assertEquals(sunday, sunday.getNextWorkingDate(calendar))
    }

    @Test
    fun `previous working date moves weekends to Friday`() {
        assertEquals(friday, saturday.getPreviousWorkingDate())
        assertEquals(friday, sunday.getPreviousWorkingDate())
        assertEquals(thursday, thursday.getPreviousWorkingDate())
    }

    @Test
    fun `next working date moves weekends to Monday`() {
        assertEquals(nextMonday, saturday.getNextWorkingDate())
        assertEquals(nextMonday, sunday.getNextWorkingDate())
        assertEquals(thursday, thursday.getNextWorkingDate())
    }

    @Test
    fun `next date type relative to today`() {
        val today = LocalDate.now()
        assertEquals(NextDateType.PREVIOUSLY, today.minusDays(1).getNextDateType())
        assertEquals(NextDateType.TODAY, today.getNextDateType())
        assertEquals(NextDateType.TOMORROW, today.plusDays(1).getNextDateType())
        assertEquals(NextDateType.NEXT_YEAR, today.plusYears(1).getStartOfYear().plusMonths(6).getNextDateType())
        assertEquals(NextDateType.LATER, today.plusYears(3).getNextDateType())
    }
}
