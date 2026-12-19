package ru.glockapps.whereismymoney.screens.settings.holidays

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import ru.glockapps.whereismymoney.common.composable.BasicButton
import ru.glockapps.whereismymoney.common.composable.BasicTextButton
import ru.glockapps.whereismymoney.common.composable.CountrySelector
import ru.glockapps.whereismymoney.common.composable.DropdownSelector
import ru.glockapps.whereismymoney.common.models.impl.GenericDropdownListItem
import ru.glockapps.whereismymoney.common.theme.Typography
import ru.glockapps.whereismymoney.common.theme.WhereIsMyMoneyTheme
import ru.glockapps.whereismymoney.model.database.entities.Holiday
import java.time.LocalDate
import ru.glockapps.whereismymoney.R.string as AppText

@Composable
internal fun HolidayImportDialog(
    state: HolidayImportState,
    usedCountryCodes: Set<String>,
    onEvent: (HolidayCalendarEvent) -> Unit,
) {
    Dialog(
        onDismissRequest = { onEvent(HolidayCalendarEvent.CancelImport) },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        HolidayImportContent(state, usedCountryCodes, onEvent)
    }
}

@Composable
private fun HolidayImportContent(
    state: HolidayImportState,
    usedCountryCodes: Set<String>,
    onEvent: (HolidayCalendarEvent) -> Unit,
) {
    val preview = state.preview
    val saving = preview != null && state.busy
    Card(
        modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth().padding(8.dp),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val body = Modifier.weight(1f, fill = false)
            val formScroll = rememberScrollState()
            LaunchedEffect(state.error) {
                if (state.error != null) formScroll.scrollTo(0)
            }
            Column(
                modifier = if (preview == null) body.verticalScroll(formScroll) else body,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = if (preview == null) stringResource(AppText.holiday_import_title)
                    else stringResource(AppText.holiday_import_preview, state.year),
                    style = Typography.titleLarge,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                )
                state.error?.let {
                    Text(stringResource(it), color = colorScheme.error, modifier = Modifier.padding(horizontal = 16.dp))
                }
                if (preview == null) {
                    HolidayImportFields(state, usedCountryCodes, onEvent)
                } else if (preview.isEmpty()) {
                    Text(stringResource(AppText.holiday_import_none), modifier = Modifier.padding(horizontal = 16.dp))
                } else {
                    HolidayTable(
                        holidays = preview,
                        modifier = Modifier.weight(1f, fill = false),
                        enabled = !saving,
                        onRemove = { onEvent(HolidayCalendarEvent.ExcludeHoliday(it)) },
                    )
                }
            }
            if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            FlowRow(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                BasicTextButton(text = AppText.cancel, enabled = !saving) {
                    onEvent(HolidayCalendarEvent.CancelImport)
                }
                if (preview == null) {
                    BasicButton(text = AppText.holiday_import_download, enabled = !state.busy && state.countryCode != null) {
                        onEvent(HolidayCalendarEvent.Download)
                    }
                } else {
                    BasicButton(text = AppText.save, enabled = !saving && preview.isNotEmpty()) {
                        onEvent(HolidayCalendarEvent.SaveImport)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HolidayImportFields(
    state: HolidayImportState,
    usedCountryCodes: Set<String>,
    onEvent: (HolidayCalendarEvent) -> Unit,
) {
    Column(
        modifier = Modifier.padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(AppText.holiday_import_source), style = Typography.bodyLarge)
        CountrySelector(
            countryCode = state.countryCode,
            usedCountryCodes = usedCountryCodes,
            modifier = Modifier.fillMaxWidth(),
            enabled = !state.busy,
            onSelect = { onEvent(HolidayCalendarEvent.SetImportCountry(it)) },
        )
        val years = remember(state.currentYear) {
            state.years.map { GenericDropdownListItem(it.toString(), it) }
        }
        DropdownSelector(
            label = AppText.holiday_import_year,
            options = years,
            selection = years.first { it.value == state.year },
            modifier = Modifier.fillMaxWidth(),
            enabled = !state.busy,
            onNewValue = { onEvent(HolidayCalendarEvent.SetImportYear(it.value as Int)) },
        )
    }
}

@Preview(name = "Ошибка загрузки", locale = "ru", widthDp = 320, heightDp = 480, fontScale = 2f)
@Composable
private fun HolidayImportErrorPreview() {
    WhereIsMyMoneyTheme {
        HolidayImportContent(HolidayImportState(countryCode = "DE", error = AppText.holiday_import_failed), setOf("DE")) {}
    }
}

@Preview(locale = "ru", widthDp = 360, heightDp = 480)
@Composable
private fun HolidayImportFormPreview() {
    WhereIsMyMoneyTheme {
        HolidayImportContent(HolidayImportState(countryCode = "DE"), setOf("DE")) {}
    }
}

@Preview(locale = "ru", widthDp = 360, heightDp = 480)
@Composable
private fun HolidayImportListPreview() {
    WhereIsMyMoneyTheme {
        val holidays = List(12) { Holiday("DE", LocalDate.of(2027, it + 1, 1)) }
        HolidayImportContent(HolidayImportState(year = 2027, countryCode = "DE", preview = holidays), setOf("DE")) {}
    }
}
