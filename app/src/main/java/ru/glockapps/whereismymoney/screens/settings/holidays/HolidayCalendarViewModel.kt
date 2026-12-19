package ru.glockapps.whereismymoney.screens.settings.holidays

import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import ru.glockapps.whereismymoney.common.snackbar.SnackbarManager
import ru.glockapps.whereismymoney.main.WhereIsMyMoneyViewModel
import ru.glockapps.whereismymoney.model.api.HolidaysApi
import ru.glockapps.whereismymoney.model.database.AppDatabase
import ru.glockapps.whereismymoney.model.database.entities.Holiday
import java.time.LocalDate
import javax.inject.Inject
import ru.glockapps.whereismymoney.R.string as AppText

@HiltViewModel
class HolidayCalendarViewModel @Inject constructor(
    appDatabase: AppDatabase,
    private val holidaysApi: HolidaysApi,
) : WhereIsMyMoneyViewModel(appDatabase) {
    private val holidayDao = appDatabase.holidayDao()
    private val settingsDao = appDatabase.settingsDao()
    private val currentDate = MutableStateFlow(LocalDate.now())
    private val excludedCountryCodes = MutableStateFlow<Set<String>>(emptySet())
    private val draft = MutableStateFlow<HolidayDraft?>(null)
    private val pendingDeletion = MutableStateFlow<Holiday?>(null)
    private val importState = MutableStateFlow<HolidayImportState?>(null)
    private var downloadJob: Job? = null

    // The screen collects this only while resumed, including after the device wakes up.
    suspend fun trackCurrentDate() {
        today.collect { currentDate.value = it }
    }

    private val filterCountries = holidayDao.selectCountryCodes()
        .map { it.toSet() }
        .distinctUntilChanged()
        .onEach { available ->
            // Drop obsolete exclusions and reset the filter if its last selected country was deleted.
            excludedCountryCodes.update { excluded ->
                val remaining = excluded intersect available
                if (remaining == available) emptySet() else remaining
            }
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val calendar = combine(settingsDao.selectSettings(), currentDate) { settings, date ->
        date.takeIf { settings.hidePastHolidays }
    }.distinctUntilChanged().flatMapLatest { fromDate ->
        combine(
            holidayDao.selectHolidays(fromDate ?: LocalDate.MIN),
            filterCountries,
            excludedCountryCodes,
        ) { holidays, available, excluded ->
            val selected = available - excluded
            HolidayCalendarState(
                holidays = if (selected == available) holidays else holidays.filter { it.countryCode in selected },
                filterCountryCodes = available,
                selectedCountryCodes = selected,
                hidePastHolidays = fromDate != null,
            )
        }
    }

    val state = combine(
        calendar,
        appDatabase.accountDao().selectUsedCountryCodes(),
        draft,
        pendingDeletion,
        importState,
    ) { calendar, codes, draft, pendingDeletion, importState ->
        calendar.copy(
            usedCountryCodes = codes.toSet(),
            draft = draft,
            pendingDeletion = pendingDeletion,
            importState = importState,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HolidayCalendarState())

    fun onEvent(event: HolidayCalendarEvent) {
        when (event) {
            is HolidayCalendarEvent.SetHidePastHolidays -> launchCatching {
                settingsDao.updateHidePastHolidays(event.hide)
            }
            is HolidayCalendarEvent.ApplyCountryFilter -> {
                val available = state.value.filterCountryCodes
                if (event.selectedCodes.any { it in available }) {
                    excludedCountryCodes.value = available - event.selectedCodes
                }
            }
            HolidayCalendarEvent.Add -> draft.update { it ?: HolidayDraft() }
            is HolidayCalendarEvent.SetCountry -> draft.update { it?.copy(countryCode = event.countryCode) }
            is HolidayCalendarEvent.SetDate -> draft.update { it?.copy(date = event.date) }
            is HolidayCalendarEvent.SetHoliday -> draft.update { it?.copy(isHoliday = event.isHoliday) }
            HolidayCalendarEvent.Cancel -> draft.value = null
            HolidayCalendarEvent.Save -> save()
            is HolidayCalendarEvent.RequestDeletion -> pendingDeletion.value = event.holiday
            HolidayCalendarEvent.CancelDeletion -> pendingDeletion.value = null
            HolidayCalendarEvent.OpenImport -> importState.update { it ?: HolidayImportState() }
            is HolidayCalendarEvent.SetImportCountry -> editImport { copy(countryCode = event.code, error = null) }
            is HolidayCalendarEvent.SetImportYear -> editImport { copy(year = event.year, error = null) }
            HolidayCalendarEvent.Download -> download()
            is HolidayCalendarEvent.ExcludeHoliday -> editImport { copy(preview = preview?.minus(event.holiday)) }
            HolidayCalendarEvent.SaveImport -> saveImport()
            HolidayCalendarEvent.CancelImport -> {
                val current = importState.value ?: return
                if (current.busy && current.preview != null) return
                downloadJob?.cancel()
                importState.value = null
            }
            HolidayCalendarEvent.ConfirmDeletion -> {
                val holiday = pendingDeletion.value ?: return
                pendingDeletion.value = null
                launchCatching { holidayDao.delete(holiday) }
            }
        }
    }

    private fun editImport(change: HolidayImportState.() -> HolidayImportState) {
        importState.update { if (it == null || it.busy) it else it.change() }
    }

    private fun download() {
        val form = importState.value ?: return
        val code = form.countryCode ?: return
        if (form.busy || form.preview != null || form.year !in form.years) return
        importState.value = form.copy(busy = true, error = null)
        downloadJob = launchCatching {
            try {
                val dates = holidaysApi.getDates(code, form.year)
                ensureActive()
                importState.value = when {
                    dates.isEmpty() -> form.copy(error = AppText.holiday_import_empty)
                    dates.any { it.year != form.year } -> form.copy(error = AppText.holiday_import_wrong_year)
                    else -> form.copy(
                        preview = dates.toSortedSet().map { Holiday(code, it, isHoliday = true) },
                        error = null,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                ensureActive()
                importState.value = form.copy(error = AppText.holiday_import_failed)
            }
        }
    }

    private fun saveImport() {
        val current = importState.value ?: return
        val code = current.countryCode ?: return
        val holidays = current.preview ?: return
        if (current.busy || holidays.isEmpty()) return
        importState.value = current.copy(busy = true, error = null)
        launchCatching {
            try {
                val dates = holidays.map { it.date }
                holidayDao.importHolidays(code, dates)
                importState.value = null
                val today = currentDate.value
                val pastHidden = state.value.hidePastHolidays && dates.any { it < today }
                SnackbarManager.showMessage(
                    if (pastHidden) AppText.holidays_saved_past_hidden else AppText.holidays_saved
                )
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                importState.value = current.copy(error = AppText.generic_error)
            }
        }
    }

    private fun save() {
        val current = draft.value ?: return
        val code = current.countryCode
        val date = current.date
        when {
            code.isNullOrBlank() -> SnackbarManager.showMessage(AppText.holiday_country_required)
            date == null -> SnackbarManager.showMessage(AppText.holiday_date_required)
            else -> launchOnce(HolidayCalendarEvent.Save) {
                if (holidayDao.insert(Holiday(code, date, isHoliday = current.isHoliday)) == -1L) {
                    SnackbarManager.showMessage(AppText.holiday_duplicate)
                } else {
                    draft.compareAndSet(current, null)
                }
            }
        }
    }
}
