package ru.glockapps.whereismymoney.screens.settings.holidays

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import ru.glockapps.whereismymoney.common.composable.BasicToolbar
import ru.glockapps.whereismymoney.common.composable.CountrySelector
import ru.glockapps.whereismymoney.common.composable.SimpleConfirmationDialog
import ru.glockapps.whereismymoney.common.composable.SingleDatePickerDialog
import ru.glockapps.whereismymoney.common.composable.rememberCountryOptions
import ru.glockapps.whereismymoney.common.models.date.DateConverter.formatShortDate
import ru.glockapps.whereismymoney.common.theme.Typography
import ru.glockapps.whereismymoney.common.theme.WhereIsMyMoneyTheme
import ru.glockapps.whereismymoney.model.database.entities.Holiday
import java.time.LocalDate
import ru.glockapps.whereismymoney.R.drawable as AppIcon
import ru.glockapps.whereismymoney.R.string as AppText

@Composable
fun HolidayCalendarScreen(viewModel: HolidayCalendarViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsState()
    HolidayCalendarContent(state, viewModel::onEvent)
}

@Composable
private fun HolidayCalendarContent(state: HolidayCalendarState, onEvent: (HolidayCalendarEvent) -> Unit) {
    val countries = rememberCountryOptions()
    val names = remember(countries) { countries.associate { it.value to it.key } }
    val listState = rememberLazyListState()
    val draft = state.draft
    BackHandler(enabled = draft != null) { onEvent(HolidayCalendarEvent.Cancel) }
    LaunchedEffect(draft != null) {
        if (draft != null) listState.animateScrollToItem(state.holidays.size)
    }

    Column(Modifier.fillMaxSize()) {
        BasicToolbar(title = AppText.holiday_calendar)
        Card(
            modifier = Modifier.fillMaxWidth().padding(4.dp),
            shape = RoundedCornerShape(8.dp),
        ) {
            HolidayRow(
                country = { Text(stringResource(AppText.accounts_add_account_country), style = Typography.labelLarge) },
                date = { Text(stringResource(AppText.holiday_date), style = Typography.labelLarge) },
            )
            HorizontalDivider()
            LazyColumn(state = listState) {
                items(state.holidays, key = { "${it.countryCode}-${it.date}" }) { holiday ->
                    val country = names[holiday.countryCode] ?: holiday.countryCode
                    val date = formatShortDate(holiday.date)
                    val remove = stringResource(AppText.holiday_remove, date, country)
                    HolidayRow(
                        country = { Text(country, style = Typography.bodyLarge) },
                        date = { Text(date, style = Typography.bodyMedium) },
                    ) {
                        OutlinedIconButton(
                            onClick = { onEvent(HolidayCalendarEvent.RequestDeletion(holiday)) },
                            modifier = Modifier.semantics { contentDescription = remove },
                            shape = CircleShape,
                            border = BorderStroke(1.dp, colorScheme.error),
                        ) {
                            Box(Modifier.size(16.dp, 2.dp).background(colorScheme.error))
                        }
                    }
                    HorizontalDivider(color = colorScheme.outlineVariant)
                }

                item(key = "editor") {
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
                                    modifier = Modifier.fillMaxWidth(),
                                    onSelect = { onEvent(HolidayCalendarEvent.SetCountry(it)) },
                                )
                            },
                            date = { HolidayDateCell(draft.date, onEvent) },
                        ) {
                            FilledIconButton(onClick = { onEvent(HolidayCalendarEvent.Save) }, shape = CircleShape) {
                                Icon(painterResource(AppIcon.ic_btn_check), stringResource(AppText.confirm))
                            }
                        }
                    }
                }
            }
        }
    }

    state.pendingDeletion?.let { holiday ->
        SimpleConfirmationDialog(
            title = stringResource(AppText.holiday_remove_title),
            description = stringResource(
                AppText.holiday_remove_confirmation,
                formatShortDate(holiday.date),
                names[holiday.countryCode] ?: holiday.countryCode,
            ),
            onDismissRequest = { onEvent(HolidayCalendarEvent.CancelDeletion) },
            onConfirmation = { onEvent(HolidayCalendarEvent.ConfirmDeletion) },
        )
    }
}

@Composable
private fun HolidayRow(
    country: @Composable () -> Unit,
    date: @Composable () -> Unit,
    action: @Composable () -> Unit = {},
) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(Modifier.weight(1.3f)) { country() }
        Box(Modifier.weight(1f)) { date() }
        Box(Modifier.width(48.dp), contentAlignment = Alignment.Center) { action() }
    }
}

@Composable
private fun HolidayDateCell(date: LocalDate?, onEvent: (HolidayCalendarEvent) -> Unit) {
    var showPicker by rememberSaveable { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colorScheme.surfaceContainerHighest, RoundedCornerShape(4.dp))
            .clickable(role = Role.Button) { showPicker = true }
            .heightIn(min = 56.dp)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = date?.let { formatShortDate(it) } ?: stringResource(AppText.accounts_add_account_country_unset),
            modifier = Modifier.weight(1f),
            style = Typography.bodyMedium,
        )
        Spacer(Modifier.width(4.dp))
        Icon(painterResource(AppIcon.ic_btn_calendar), stringResource(AppText.holiday_date), Modifier.size(18.dp))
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
                holidays = listOf(Holiday("DE", LocalDate.of(2027, 1, 1)), Holiday("GB", LocalDate.of(2027, 3, 26))),
                draft = HolidayDraft(),
            ),
            onEvent = {},
        )
    }
}
