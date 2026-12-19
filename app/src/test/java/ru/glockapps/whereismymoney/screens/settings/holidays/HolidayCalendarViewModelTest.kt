package ru.glockapps.whereismymoney.screens.settings.holidays

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceUntilIdle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.glockapps.whereismymoney.model.api.HolidaysApi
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
    private val unusedApi = HolidaysApi { _, _ -> error("Unexpected API call") }

    @Test
    fun `import previews unique dates and saves only the holidays kept by the user`() = dbTest {
        val year = LocalDate.now().year
        val first = LocalDate.of(year + 1, 1, 1)
        val working = Holiday("DE", first, false)
        val otherCountry = Holiday("FR", first, false)
        val excluded = Holiday("DE", first.plusDays(1), false)
        val existing = Holiday("DE", first.plusDays(2))
        val added = Holiday("DE", first.plusDays(3))
        val original = listOf(working, otherCountry, excluded, existing)
        original.forEach { db.holidayDao().insert(it) }
        val calls = mutableListOf<Pair<String, Int>>()
        val vm = HolidayCalendarViewModel(db) { code, requestedYear ->
            calls.add(code to requestedYear)
            listOf(added.date, first, excluded.date, existing.date, first)
        }
        keepCollecting(vm.state)
        vm.onEvent(HolidayCalendarEvent.OpenImport)
        vm.onEvent(HolidayCalendarEvent.Download)
        advanceUntilIdle()
        val form = vm.state.value.importState!!
        assertEquals(year, form.year)
        assertEquals((year - 1)..(year + 2), form.years)
        assertTrue(calls.isEmpty())
        vm.onEvent(HolidayCalendarEvent.SetImportCountry("DE"))
        vm.onEvent(HolidayCalendarEvent.SetImportYear(year + 1))
        vm.onEvent(HolidayCalendarEvent.Download)
        vm.onEvent(HolidayCalendarEvent.Download)
        advanceUntilIdle()
        assertEquals(listOf("DE" to year + 1), calls)
        val preview = listOf(working.copy(isHoliday = true), excluded.copy(isHoliday = true), existing, added)
        assertEquals(preview, vm.state.value.importState!!.preview)
        vm.onEvent(HolidayCalendarEvent.ExcludeHoliday(preview[1]))
        advanceUntilIdle()
        assertEquals(preview - preview[1], vm.state.value.importState!!.preview)
        assertEquals(original, db.holidayDao().selectHolidays().first())

        vm.onEvent(HolidayCalendarEvent.SaveImport)
        vm.onEvent(HolidayCalendarEvent.SaveImport)
        advanceUntilIdle()
        val expected = listOf(preview.first(), otherCountry, excluded, existing, added)
        assertEquals(expected, db.holidayDao().selectHolidays().first())
        assertEquals(expected, vm.state.value.holidays)
        assertEquals(AppText.holidays_saved, lastSnackbarResource())
        assertNull(vm.state.value.importState)
    }

    @Test
    fun `a date outside the requested year rejects the entire response and allows retry`() = dbTest {
        val first = LocalDate.now().withDayOfYear(1)
        val working = Holiday("DE", first.minusDays(1), isHoliday = false)
        db.holidayDao().insert(working)
        var response = listOf(first, working.date)
        val vm = HolidayCalendarViewModel(db) { _, _ -> response }
        keepCollecting(vm.state)
        vm.onEvent(HolidayCalendarEvent.OpenImport)
        vm.onEvent(HolidayCalendarEvent.SetImportCountry("DE"))
        vm.onEvent(HolidayCalendarEvent.Download)
        advanceUntilIdle()

        val form = vm.state.value.importState!!
        assertEquals(AppText.holiday_import_wrong_year, form.error)
        assertFalse(form.busy)
        assertNull(form.preview)
        vm.onEvent(HolidayCalendarEvent.SaveImport)
        advanceUntilIdle()
        assertEquals(listOf(working), db.holidayDao().selectHolidays().first())

        response = listOf(first)
        vm.onEvent(HolidayCalendarEvent.Download)
        advanceUntilIdle()
        assertNull(vm.state.value.importState!!.error)
        assertEquals(listOf(Holiday("DE", first)), vm.state.value.importState!!.preview)
    }

    @Test
    fun `import only reports hidden dates when the filter hides a saved holiday`() = dbTest {
        val today = Holiday("DE", LocalDate.now())
        val past = Holiday("DE", today.date.withDayOfYear(1).minusDays(1))
        val holidays = listOf(past, today)
        val vm = HolidayCalendarViewModel(db) { _, year ->
            holidays.map { it.date }.filter { it.year == year }
        }
        keepCollecting(vm.state)
        fun saveYear(year: Int) {
            vm.onEvent(HolidayCalendarEvent.OpenImport)
            vm.onEvent(HolidayCalendarEvent.SetImportCountry("DE"))
            vm.onEvent(HolidayCalendarEvent.SetImportYear(year))
            vm.onEvent(HolidayCalendarEvent.Download)
            advanceUntilIdle()
            vm.onEvent(HolidayCalendarEvent.SaveImport)
            advanceUntilIdle()
            assertNull(vm.state.value.importState)
        }

        saveYear(past.date.year)
        assertEquals(AppText.holidays_saved_past_hidden, lastSnackbarResource())
        assertTrue(db.settingsDao().selectSettingsOnce().hidePastHolidays)
        assertEquals(listOf(past), db.holidayDao().selectHolidays().first())
        assertTrue(vm.state.value.holidays.isEmpty())

        saveYear(today.date.year)
        assertEquals(AppText.holidays_saved, lastSnackbarResource())
        assertEquals(listOf(today), vm.state.value.holidays)

        vm.onEvent(HolidayCalendarEvent.SetHidePastHolidays(false))
        advanceUntilIdle()
        saveYear(past.date.year)
        assertEquals(AppText.holidays_saved, lastSnackbarResource())
        assertFalse(db.settingsDao().selectSettingsOnce().hidePastHolidays)
        assertEquals(holidays, vm.state.value.holidays)
    }

    @Test
    fun `cancelling the preview or an active request cannot change saved days`() = dbTest {
        val working = holiday.copy(isHoliday = false)
        db.holidayDao().insert(working)
        val response = CompletableDeferred<List<LocalDate>>()
        val vm = HolidayCalendarViewModel(db) { _, _ -> response.await() }
        keepCollecting(vm.state)
        fun download() {
            vm.onEvent(HolidayCalendarEvent.OpenImport)
            vm.onEvent(HolidayCalendarEvent.SetImportCountry("DE"))
            vm.onEvent(HolidayCalendarEvent.SetImportYear(date.year))
            vm.onEvent(HolidayCalendarEvent.Download)
        }
        download()
        advanceUntilIdle()
        assertTrue(vm.state.value.importState!!.busy)
        vm.onEvent(HolidayCalendarEvent.CancelImport)
        response.complete(listOf(date))
        advanceUntilIdle()
        assertNull(vm.state.value.importState)

        download()
        advanceUntilIdle()
        assertEquals(listOf(holiday), vm.state.value.importState!!.preview)
        vm.onEvent(HolidayCalendarEvent.CancelImport)
        advanceUntilIdle()
        assertNull(vm.state.value.importState)
        assertEquals(listOf(working), db.holidayDao().selectHolidays().first())
    }

    @Test
    fun `failed and empty downloads allow retry without any writes`() = dbTest {
        var attempt = 0
        val vm = HolidayCalendarViewModel(db) { _, _ ->
            if (++attempt == 1) error("network down")
            emptyList()
        }
        keepCollecting(vm.state)
        vm.onEvent(HolidayCalendarEvent.OpenImport)
        vm.onEvent(HolidayCalendarEvent.SetImportCountry("DE"))
        vm.onEvent(HolidayCalendarEvent.Download)
        advanceUntilIdle()
        assertEquals(AppText.holiday_import_failed, vm.state.value.importState!!.error)
        assertFalse(vm.state.value.importState!!.busy)
        vm.onEvent(HolidayCalendarEvent.Download)
        advanceUntilIdle()
        assertEquals(AppText.holiday_import_empty, vm.state.value.importState!!.error)
        assertTrue(db.holidayDao().selectHolidays().first().isEmpty())
    }

    @Test
    fun `country selection combines with the date filter and leaves all calendar choices available`() = dbTest {
        val today = LocalDate.now()
        val past = Holiday("US", today.minusDays(1))
        val current = Holiday("DE", today)
        val other = Holiday("FR", today)
        val working = Holiday("DE", today.plusDays(1), isHoliday = false)
        val all = listOf(past, current, other, working)
        all.reversed().forEach { db.holidayDao().insert(it) }
        val vm = HolidayCalendarViewModel(db, unusedApi)
        keepCollecting(vm.state)
        val countries = setOf("DE", "FR", "US")
        assertEquals(countries, vm.state.value.filterCountryCodes)
        assertEquals(countries, vm.state.value.selectedCountryCodes)

        val selected = setOf("DE", "US")
        vm.onEvent(HolidayCalendarEvent.ApplyCountryFilter(selected))
        advanceUntilIdle()
        assertEquals(listOf(current, working), vm.state.value.holidays)
        assertEquals(countries, vm.state.value.filterCountryCodes)

        vm.onEvent(HolidayCalendarEvent.SetHidePastHolidays(false))
        advanceUntilIdle()
        assertEquals(selected, vm.state.value.selectedCountryCodes)
        assertEquals(listOf(past, current, working), vm.state.value.holidays)
        assertEquals(all, db.holidayDao().selectHolidays().first())

        vm.onEvent(HolidayCalendarEvent.ApplyCountryFilter(countries))
        advanceUntilIdle()
        assertEquals(all, vm.state.value.holidays)
    }

    @Test
    fun `deleting the last selected country resets the filter and new countries remain visible`() = dbTest {
        val other = Holiday("FR", date)
        db.holidayDao().insert(holiday)
        db.holidayDao().insert(other)
        val vm = HolidayCalendarViewModel(db, unusedApi)
        keepCollecting(vm.state)
        vm.onEvent(HolidayCalendarEvent.ApplyCountryFilter(setOf("DE")))
        advanceUntilIdle()
        assertEquals(listOf(holiday), vm.state.value.holidays)

        vm.onEvent(HolidayCalendarEvent.RequestDeletion(holiday))
        vm.onEvent(HolidayCalendarEvent.ConfirmDeletion)
        advanceUntilIdle()
        assertEquals(setOf("FR"), vm.state.value.filterCountryCodes)
        assertEquals(setOf("FR"), vm.state.value.selectedCountryCodes)
        assertEquals(listOf(other), vm.state.value.holidays)

        val imported = Holiday("GB", date.plusDays(1))
        db.holidayDao().importHolidays(imported.countryCode, listOf(imported.date))
        advanceUntilIdle()
        assertEquals(setOf("FR", "GB"), vm.state.value.selectedCountryCodes)
        assertEquals(listOf(other, imported), vm.state.value.holidays)
    }

    @Test
    fun `hide past holidays keeps today and persists across screen openings`() = dbTest {
        val today = LocalDate.now()
        val past = Holiday("DE", today.minusDays(2))
        val pastWorkingDay = Holiday("DE", today.minusDays(1), isHoliday = false)
        val current = Holiday("DE", today)
        val upcoming = Holiday("FR", today.plusDays(1))
        val all = listOf(past, pastWorkingDay, current, upcoming)
        all.reversed().forEach { db.holidayDao().insert(it) }

        val viewModel = HolidayCalendarViewModel(db, unusedApi)
        keepCollecting(viewModel.state)
        assertTrue(viewModel.state.value.hidePastHolidays)
        assertEquals(listOf(current, upcoming), viewModel.state.value.holidays)

        viewModel.onEvent(HolidayCalendarEvent.SetHidePastHolidays(false))
        advanceUntilIdle()
        assertFalse(db.settingsDao().selectSettingsOnce().hidePastHolidays)
        assertEquals(all, viewModel.state.value.holidays)

        val reopened = HolidayCalendarViewModel(db, unusedApi)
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
        val viewModel = HolidayCalendarViewModel(db, unusedApi)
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
        val viewModel = HolidayCalendarViewModel(db, unusedApi)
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
        val viewModel = HolidayCalendarViewModel(db, unusedApi)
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
        val viewModel = HolidayCalendarViewModel(db, unusedApi)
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
