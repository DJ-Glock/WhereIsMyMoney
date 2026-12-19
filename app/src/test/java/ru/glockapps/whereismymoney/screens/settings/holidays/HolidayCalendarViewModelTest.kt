package ru.glockapps.whereismymoney.screens.settings.holidays

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceUntilIdle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.glockapps.whereismymoney.model.database.entities.Holiday
import ru.glockapps.whereismymoney.testing.DatabaseTest
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import ru.glockapps.whereismymoney.R.string as AppText

@OptIn(ExperimentalCoroutinesApi::class)
class HolidayCalendarViewModelTest : DatabaseTest() {
    private val date = LocalDate.now().with(TemporalAdjusters.next(DayOfWeek.FRIDAY))
    private val holiday = Holiday("DE", date)

    @Test
    fun `hide past holidays keeps today and persists across screen openings`() = dbTest {
        val today = LocalDate.now()
        val past = Holiday("DE", today.minusDays(2))
        val pastWorkingDay = Holiday("DE", today.minusDays(1), isHoliday = false)
        val current = Holiday("DE", today)
        val upcoming = Holiday("FR", today.plusDays(1))
        val all = listOf(past, pastWorkingDay, current, upcoming)
        all.reversed().forEach { db.holidayDao().insert(it) }

        val viewModel = HolidayCalendarViewModel(db)
        keepCollecting(viewModel.state)
        assertTrue(viewModel.state.value.hidePastHolidays)
        assertEquals(listOf(current, upcoming), viewModel.state.value.holidays)

        viewModel.onEvent(HolidayCalendarEvent.SetHidePastHolidays(false))
        advanceUntilIdle()
        assertFalse(db.settingsDao().selectSettingsOnce().hidePastHolidays)
        assertEquals(all, viewModel.state.value.holidays)

        val reopened = HolidayCalendarViewModel(db)
        keepCollecting(reopened.state)
        assertFalse(reopened.state.value.hidePastHolidays)
        assertEquals(all, reopened.state.value.holidays)
        reopened.onEvent(HolidayCalendarEvent.SetHidePastHolidays(true))
        advanceUntilIdle()
        assertEquals(listOf(current, upcoming), reopened.state.value.holidays)
        assertEquals(all, db.holidayDao().selectHolidays().first())
    }

    @Test
    fun `draft starts empty and missing fields prevent saving`() = dbTest {
        val viewModel = HolidayCalendarViewModel(db)
        keepCollecting(viewModel.state)
        viewModel.onEvent(HolidayCalendarEvent.Add)
        advanceUntilIdle()
        assertEquals(HolidayDraft(), viewModel.state.value.draft)

        viewModel.onEvent(HolidayCalendarEvent.Save)
        advanceUntilIdle()
        assertEquals(AppText.holiday_country_required, lastSnackbarResource())

        viewModel.onEvent(HolidayCalendarEvent.SetCountry("DE"))
        viewModel.onEvent(HolidayCalendarEvent.Save)
        advanceUntilIdle()
        assertEquals(AppText.holiday_date_required, lastSnackbarResource())
        assertEquals(HolidayDraft("DE", null), viewModel.state.value.draft)

        viewModel.onEvent(HolidayCalendarEvent.Cancel)
        advanceUntilIdle()
        assertNull(viewModel.state.value.draft)
        assertTrue(db.holidayDao().selectHolidays().first().isEmpty())
    }

    @Test
    fun `a working day can be saved and the next draft defaults to a holiday`() = dbTest {
        val viewModel = HolidayCalendarViewModel(db)
        keepCollecting(viewModel.state)
        val saturday = date.plusDays(1)
        viewModel.onEvent(HolidayCalendarEvent.Add)
        viewModel.onEvent(HolidayCalendarEvent.SetCountry("DE"))
        viewModel.onEvent(HolidayCalendarEvent.SetDate(saturday))
        viewModel.onEvent(HolidayCalendarEvent.SetHoliday(false))
        viewModel.onEvent(HolidayCalendarEvent.Save)
        advanceUntilIdle()
        val workingDay = Holiday("DE", saturday, isHoliday = false)
        assertEquals(workingDay, db.holidayDao().selectHolidays().first().single())

        viewModel.onEvent(HolidayCalendarEvent.Add)
        advanceUntilIdle()
        assertTrue(viewModel.state.value.draft!!.isHoliday)
        viewModel.onEvent(HolidayCalendarEvent.SetCountry("DE"))
        viewModel.onEvent(HolidayCalendarEvent.SetDate(saturday))
        viewModel.onEvent(HolidayCalendarEvent.Save)
        advanceUntilIdle()
        assertEquals(AppText.holiday_duplicate, lastSnackbarResource())
        assertEquals(workingDay, viewModel.state.value.holidays.single())
    }

    @Test
    fun `duplicate keeps draft and changing country allows the same date`() = dbTest {
        val later = Holiday("DE", date.plusDays(2))
        db.holidayDao().insert(later)
        db.holidayDao().insert(holiday)
        val account = insertAccount(id = 1)
        db.accountDao().update(account.copy(countryCode = "FR"))
        val viewModel = HolidayCalendarViewModel(db)
        keepCollecting(viewModel.state)
        assertEquals(setOf("FR"), viewModel.state.value.usedCountryCodes)

        viewModel.onEvent(HolidayCalendarEvent.Add)
        viewModel.onEvent(HolidayCalendarEvent.SetCountry("DE"))
        viewModel.onEvent(HolidayCalendarEvent.SetDate(date))
        viewModel.onEvent(HolidayCalendarEvent.Save)
        advanceUntilIdle()
        assertEquals(AppText.holiday_duplicate, lastSnackbarResource())
        assertEquals(HolidayDraft("DE", date), viewModel.state.value.draft)
        assertEquals(listOf(holiday, later), viewModel.state.value.holidays)

        viewModel.onEvent(HolidayCalendarEvent.SetCountry("FR"))
        viewModel.onEvent(HolidayCalendarEvent.Save)
        viewModel.onEvent(HolidayCalendarEvent.Save)
        advanceUntilIdle()
        assertNull(viewModel.state.value.draft)
        assertEquals(listOf(holiday, Holiday("FR", date), later), viewModel.state.value.holidays)
    }

    @Test
    fun `only confirmation deletes the requested country and date`() = dbTest {
        val sameDate = Holiday("FR", date)
        val sameCountry = Holiday("DE", date.plusDays(1))
        listOf(holiday, sameDate, sameCountry).forEach { db.holidayDao().insert(it) }
        val viewModel = HolidayCalendarViewModel(db)
        keepCollecting(viewModel.state)
        viewModel.onEvent(HolidayCalendarEvent.RequestDeletion(holiday))
        advanceUntilIdle()
        assertEquals(holiday, viewModel.state.value.pendingDeletion)
        viewModel.onEvent(HolidayCalendarEvent.CancelDeletion)
        advanceUntilIdle()
        assertNull(viewModel.state.value.pendingDeletion)
        assertEquals(3, viewModel.state.value.holidays.size)

        viewModel.onEvent(HolidayCalendarEvent.RequestDeletion(holiday))
        viewModel.onEvent(HolidayCalendarEvent.ConfirmDeletion)
        advanceUntilIdle()
        assertNull(viewModel.state.value.pendingDeletion)
        assertEquals(listOf(sameDate, sameCountry), viewModel.state.value.holidays)
    }
}
