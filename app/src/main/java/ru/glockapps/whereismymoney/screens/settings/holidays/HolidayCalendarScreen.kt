package ru.glockapps.whereismymoney.screens.settings.holidays

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import ru.glockapps.whereismymoney.common.composable.BasicToolbar
import ru.glockapps.whereismymoney.common.composable.CountrySelector
import ru.glockapps.whereismymoney.common.composable.SimpleConfirmationDialog
import ru.glockapps.whereismymoney.common.composable.SingleDatePickerDialog
import ru.glockapps.whereismymoney.common.composable.rememberCountryOptions
import ru.glockapps.whereismymoney.common.models.date.DateConverter.formatShortDate
import ru.glockapps.whereismymoney.common.models.impl.GenericDropdownListItem
import ru.glockapps.whereismymoney.common.theme.Typography
import ru.glockapps.whereismymoney.common.theme.WhereIsMyMoneyTheme
import ru.glockapps.whereismymoney.model.database.entities.Holiday
import java.time.LocalDate
import ru.glockapps.whereismymoney.R.drawable as AppIcon
import ru.glockapps.whereismymoney.R.string as AppText

@Composable
fun HolidayCalendarScreen(viewModel: HolidayCalendarViewModel = hiltViewModel()) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle, viewModel) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { viewModel.trackCurrentDate() }
    }
    val state by viewModel.state.collectAsState()
    HolidayCalendarContent(state, viewModel::onEvent)
}

@Composable
private fun HolidayCalendarContent(state: HolidayCalendarState, onEvent: (HolidayCalendarEvent) -> Unit) {
    val countries = rememberCountryOptions()
    val listState = rememberLazyListState()
    val draft = state.draft
    BackHandler(enabled = draft != null) { onEvent(HolidayCalendarEvent.Cancel) }
    LaunchedEffect(draft != null) {
        if (draft != null) listState.animateScrollToItem(state.holidays.size)
    }

    Column(Modifier.fillMaxSize()) {
        BasicToolbar(title = AppText.holiday_calendar) {
            var menuOpen by remember { mutableStateOf(false) }
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(painterResource(AppIcon.ic_btn_vertical_dots), stringResource(AppText.more))
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(AppText.holiday_import_menu)) },
                        onClick = {
                            menuOpen = false
                            onEvent(HolidayCalendarEvent.OpenImport)
                        },
                    )
                }
            }
        }
        Card(
            modifier = Modifier.fillMaxWidth().weight(1f, fill = false).padding(4.dp),
            shape = RoundedCornerShape(8.dp),
        ) {
            HolidayTable(
                holidays = state.holidays,
                listState = listState,
                countries = countries,
                onRemove = { onEvent(HolidayCalendarEvent.RequestDeletion(it)) },
                countryHeader = {
                    HolidayCountryFilter(
                        countries = countries,
                        available = state.filterCountryCodes,
                        selectedCodes = state.selectedCountryCodes,
                        onApply = { selected ->
                            onEvent(HolidayCalendarEvent.ApplyCountryFilter(selected))
                            if (draft == null) listState.requestScrollToItem(0)
                        },
                    )
                },
            ) {
                if (draft == null) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        FilledIconButton(onClick = { onEvent(HolidayCalendarEvent.Add) }, shape = CircleShape) {
                            Icon(painterResource(AppIcon.ic_btn_plus), stringResource(AppText.holiday_add),
                                modifier = Modifier.size(28.dp))
                        }
                    }
                } else {
                    HolidayRow(
                        country = {
                            CountrySelector(
                                countryCode = draft.countryCode,
                                usedCountryCodes = state.usedCountryCodes,
                                countries = countries,
                                compact = true,
                                modifier = Modifier.fillMaxWidth(),
                                onSelect = { onEvent(HolidayCalendarEvent.SetCountry(it)) },
                            )
                        },
                        date = { HolidayDateCell(draft.date, onEvent) },
                        flag = {
                            val label = stringResource(AppText.holiday_flag)
                            Checkbox(
                                checked = draft.isHoliday,
                                onCheckedChange = { onEvent(HolidayCalendarEvent.SetHoliday(it)) },
                                modifier = Modifier.semantics { contentDescription = label },
                            )
                        },
                    ) {
                        FilledIconButton(onClick = { onEvent(HolidayCalendarEvent.Save) }, shape = CircleShape) {
                            Icon(painterResource(AppIcon.ic_btn_check), stringResource(AppText.confirm))
                        }
                    }
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .toggleable(
                    value = state.hidePastHolidays,
                    role = Role.Checkbox,
                    onValueChange = { onEvent(HolidayCalendarEvent.SetHidePastHolidays(it)) },
                )
                .heightIn(min = 48.dp)
                .padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Checkbox(checked = state.hidePastHolidays, onCheckedChange = null)
            Text(stringResource(AppText.hide_past_holidays), style = Typography.bodyLarge)
        }
    }

    state.importState?.let { HolidayImportDialog(it, state.usedCountryCodes, onEvent) }

    state.pendingDeletion?.let { holiday ->
        SimpleConfirmationDialog(
            title = stringResource(
                if (holiday.isHoliday) AppText.holiday_remove_title else AppText.working_day_remove_title,
            ),
            description = stringResource(
                if (holiday.isHoliday) AppText.holiday_remove_confirmation else AppText.working_day_remove_confirmation,
                formatShortDate(holiday.date),
                countries.firstOrNull { it.value == holiday.countryCode }?.key ?: holiday.countryCode,
            ),
            onDismissRequest = { onEvent(HolidayCalendarEvent.CancelDeletion) },
            onConfirmation = { onEvent(HolidayCalendarEvent.ConfirmDeletion) },
        )
    }
}

@Composable
internal fun HolidayTable(
    holidays: List<Holiday>,
    onRemove: (Holiday) -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    countries: List<GenericDropdownListItem> = rememberCountryOptions(),
    enabled: Boolean = true,
    countryHeader: @Composable () -> Unit = {
        Text(stringResource(AppText.accounts_add_account_country), style = Typography.labelLarge)
    },
    editor: (@Composable () -> Unit)? = null,
) {
    val names = remember(countries) { countries.associate { it.value to it.key } }
    Column(modifier.fillMaxWidth()) {
        HolidayRow(
            country = countryHeader,
            date = { Text(stringResource(AppText.holiday_date), style = Typography.labelLarge) },
            flag = { Text(stringResource(AppText.holiday_flag), style = Typography.labelLarge) },
        )
        HorizontalDivider()
        LazyColumn(state = listState) {
            items(holidays, key = { "${it.countryCode}-${it.date}" }) { holiday ->
                val country = names[holiday.countryCode] ?: holiday.countryCode
                val date = formatShortDate(holiday.date)
                val remove = stringResource(
                    when {
                        editor == null -> AppText.holiday_import_exclude
                        holiday.isHoliday -> AppText.holiday_remove
                        else -> AppText.working_day_remove
                    },
                    date,
                    country,
                )
                HolidayRow(
                    country = { Text(country, style = Typography.bodyLarge) },
                    date = { Text(date, style = Typography.bodyMedium) },
                    flag = {
                        val status = stringResource(if (holiday.isHoliday) AppText.holiday_flag else AppText.working_day)
                        Checkbox(
                            checked = holiday.isHoliday,
                            onCheckedChange = null,
                            modifier = Modifier.semantics { contentDescription = status },
                        )
                    },
                ) {
                    OutlinedIconButton(
                        onClick = { onRemove(holiday) },
                        enabled = enabled,
                        modifier = Modifier.semantics { contentDescription = remove },
                        shape = CircleShape,
                        border = BorderStroke(1.dp, colorScheme.error),
                    ) {
                        Box(Modifier.size(16.dp, 2.dp).background(colorScheme.error))
                    }
                }
                HorizontalDivider(color = colorScheme.outlineVariant)
            }
            if (editor != null) item(key = "editor") { editor() }
        }
    }
}

@Composable
private fun HolidayRow(
    country: @Composable () -> Unit,
    date: @Composable () -> Unit,
    flag: @Composable () -> Unit,
    action: @Composable () -> Unit = {},
) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(Modifier.weight(1.2f)) { country() }
        Box(Modifier.weight(1f)) { date() }
        Box(Modifier.width(76.dp), contentAlignment = Alignment.Center) { flag() }
        Box(Modifier.width(48.dp), contentAlignment = Alignment.Center) { action() }
    }
}

@Composable
private fun HolidayDateCell(date: LocalDate?, onEvent: (HolidayCalendarEvent) -> Unit) {
    var showPicker by rememberSaveable { mutableStateOf(false) }
    val label = stringResource(AppText.holiday_date)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button) { showPicker = true }
            .heightIn(min = 48.dp)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.CenterStart,
    ) {
        if (date == null) {
            Icon(painterResource(AppIcon.ic_btn_calendar), contentDescription = null, modifier = Modifier.size(24.dp))
        } else {
            Text(formatShortDate(date), style = Typography.bodyMedium)
        }
    }
    if (showPicker) {
        SingleDatePickerDialog(
            initialDate = date,
            onConfirm = {
                onEvent(HolidayCalendarEvent.SetDate(it))
                showPicker = false
            },
            onDismiss = { showPicker = false },
        )
    }
}

@Preview(showBackground = true, locale = "ru", widthDp = 360, heightDp = 480)
@Composable
private fun HolidayCalendarPreview() {
    WhereIsMyMoneyTheme {
        HolidayCalendarContent(
            state = HolidayCalendarState(
                holidays = listOf(
                    Holiday("DE", LocalDate.of(2027, 1, 1), isHoliday = true),
                    Holiday("GB", LocalDate.of(2027, 3, 27), isHoliday = false),
                ),
                filterCountryCodes = setOf("DE", "GB"),
                selectedCountryCodes = setOf("DE", "GB"),
                draft = HolidayDraft(),
            ),
            onEvent = {},
        )
    }
}
