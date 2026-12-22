package ru.glockapps.whereismymoney.screens.settings

import android.annotation.SuppressLint
import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import de.raphaelebner.roomdatabasebackup.core.RoomBackup
import ru.glockapps.whereismymoney.BuildConfig
import ru.glockapps.whereismymoney.common.composable.BasicButton
import ru.glockapps.whereismymoney.common.composable.BasicToolbar
import ru.glockapps.whereismymoney.common.composable.DropdownSelector
import ru.glockapps.whereismymoney.common.composable.NumericTextField
import ru.glockapps.whereismymoney.common.ext.fractionLength
import ru.glockapps.whereismymoney.common.ext.inverseRate
import ru.glockapps.whereismymoney.common.ext.isBoundedDecimalInput
import ru.glockapps.whereismymoney.common.ext.toFxRateString
import ru.glockapps.whereismymoney.common.ext.withoutForbiddenChars
import ru.glockapps.whereismymoney.common.models.currency.PriceFormatter
import ru.glockapps.whereismymoney.common.models.currency.PriceFormatter.FX_RATE_MAX_DECIMALS
import ru.glockapps.whereismymoney.common.models.impl.CurrencyDropdownListItem
import ru.glockapps.whereismymoney.common.models.impl.GenericDropdownListItem
import ru.glockapps.whereismymoney.common.theme.Typography
import ru.glockapps.whereismymoney.common.theme.WhereIsMyMoneyTheme
import ru.glockapps.whereismymoney.common.ui.Constants.DEFAULT_MAX_NUMERIC_TEXT_FIELD_LENGTH
import ru.glockapps.whereismymoney.model.database.entities.FxRateOverride
import java.math.BigDecimal
import java.util.Currency
import ru.glockapps.whereismymoney.R.drawable as AppIcon
import ru.glockapps.whereismymoney.R.string as AppText

@Composable
@ExperimentalMaterial3Api
fun SettingsScreen(
    roomBackup: RoomBackup,
    appContext: Context,
    onHolidayCalendar: () -> Unit,
    onNotificationImport: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state: SettingsState by viewModel.state.collectAsState()

    SettingsScreenContent(
        state = state,
        onEvent = viewModel::onEvent,
        onHolidayCalendar = onHolidayCalendar,
        onNotificationImport = onNotificationImport,
        onBackup = { viewModel.onEvent(SettingsEvent.BackupDatabase(roomBackup, appContext)) },
        onRestore = { viewModel.onEvent(SettingsEvent.RestoreDatabase(roomBackup, appContext)) },
    )
}

@SuppressLint("UnusedMaterial3ScaffoldPaddingParameter")
@Composable
@ExperimentalMaterial3Api
fun SettingsScreenContent(
    state: SettingsState,
    onEvent: (SettingsEvent) -> Unit,
    onHolidayCalendar: () -> Unit,
    onNotificationImport: () -> Unit,
    onBackup: () -> Unit,
    onRestore: () -> Unit,
) {
    Scaffold {
        Column(modifier = Modifier.fillMaxSize()) {
            BasicToolbar(title = AppText.settings)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
            ) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    shape = RoundedCornerShape(8.dp),
                ) {
                    val options = remember { PriceFormatter.dropdownCountryList() }
                    DropdownSelector(
                        label = AppText.settings_default_currency,
                        options = options,
                        selection = CurrencyDropdownListItem(state.settings.defaultCurrency),
                        modifier = Modifier.fillMaxWidth(),
                        onNewValue = { onEvent(SettingsEvent.SetDefaultCurrency(it.value as Currency)) },
                    )
                }

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    shape = RoundedCornerShape(8.dp),
                ) {
                    FxRateOverridesTable(state, onEvent)
                }

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    shape = RoundedCornerShape(8.dp),
                ) {
                    BasicButton(
                        text = AppText.holiday_calendar,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(8.dp),
                        action = onHolidayCalendar,
                    )
                }

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    shape = RoundedCornerShape(8.dp),
                ) {
                    BasicButton(
                        text = AppText.bank_notifications,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(8.dp),
                        action = onNotificationImport,
                    )
                }

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        BasicButton(text = AppText.settings_backup_database, modifier = Modifier.fillMaxWidth()) {
                            onBackup()
                        }
                        // Red: restore replaces all current data
                        BasicButton(
                            text = AppText.settings_restore_database,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colorScheme.error,
                                contentColor = colorScheme.onError,
                            ),
                        ) {
                            onRestore()
                        }
                    }
                }
            }

            Text(
                text = stringResource(AppText.settings_version, BuildConfig.VERSION_NAME),
                style = Typography.bodySmall,
                color = colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(vertical = 12.dp),
            )
        }
    }
}

@Composable
@ExperimentalMaterial3Api
private fun FxRateOverridesTable(state: SettingsState, onEvent: (SettingsEvent) -> Unit) {
    val draft = state.fxRateOverrideDraft

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(stringResource(AppText.settings_fx_overrides_title), style = Typography.titleMedium)
        Text(stringResource(AppText.settings_fx_overrides_hint), style = Typography.bodySmall)

        if (state.fxRateOverrides.isNotEmpty()) {
            val rateLabel = stringResource(AppText.settings_fx_override_rate)
            FxRateOverrideRow(
                first = stringResource(AppText.settings_fx_override_currency_1),
                second = stringResource(AppText.settings_fx_override_currency_2),
                style = Typography.labelLarge,
                rate = { modifier -> Text(rateLabel, style = Typography.labelLarge, modifier = modifier) },
            )
        }

        state.fxRateOverrides.forEach { override ->
            when {
                draft?.id != override.id -> FxRateOverrideRow(
                    first = override.baseCcy.currencyCode,
                    second = override.targetCcy.currencyCode,
                    style = Typography.bodyLarge,
                    modifier = Modifier.clickable { onEvent(SettingsEvent.EditFxRateOverride(override)) },
                    rate = { modifier ->
                        Text(
                            text = override.rate.toFxRateString(),
                            style = Typography.bodyLarge,
                            modifier = modifier
                                .clickable { onEvent(SettingsEvent.EditFxRateOverride(override, rateOnly = true)) }
                                .padding(vertical = 12.dp),
                        )
                    },
                ) {
                    IconButton(onClick = { onEvent(SettingsEvent.DeleteFxRateOverride(override)) }) {
                        Icon(
                            painter = painterResource(AppIcon.ic_btn_clear),
                            contentDescription = stringResource(AppText.context_menu_remove),
                            tint = colorScheme.error,
                        )
                    }
                }

                draft.rateOnly -> FxRateOverrideRateEditor(draft, onEvent)

                else -> FxRateOverrideEditor(draft, onEvent)
            }
        }

        when {
            draft == null -> BasicButton(text = AppText.settings_fx_override_add, modifier = Modifier.fillMaxWidth()) {
                onEvent(SettingsEvent.AddFxRateOverride)
            }

            draft.id == null -> FxRateOverrideEditor(draft, onEvent)
        }
    }
}

@Composable
private fun FxRateOverrideRow(
    first: String,
    second: String,
    style: TextStyle,
    rate: @Composable (Modifier) -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(first, style = style, modifier = Modifier.weight(1f))
        Text(second, style = style, modifier = Modifier.weight(1f))
        rate(Modifier.weight(1f))
        Row(
            modifier = Modifier.widthIn(min = 48.dp),
            horizontalArrangement = Arrangement.Center,
            content = actions,
        )
    }
}

@Composable
private fun FxRateOverrideRateEditor(draft: FxRateOverrideDraft, onEvent: (SettingsEvent) -> Unit) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    var rateValue by remember { mutableStateOf(TextFieldValue(draft.rate, TextRange(draft.rate.length))) }

    FxRateOverrideRow(
        first = draft.baseCcy.currencyCode,
        second = draft.targetCcy.currencyCode,
        style = Typography.bodyLarge,
        rate = { modifier ->
            TextField(
                value = rateValue,
                onValueChange = {
                    val text = it.text
                    if (text.length <= DEFAULT_MAX_NUMERIC_TEXT_FIELD_LENGTH &&
                        text.isBoundedDecimalInput() && text.fractionLength() <= FX_RATE_MAX_DECIMALS
                    ) {
                        rateValue = it.copy(text = text.withoutForbiddenChars())
                        onEvent(SettingsEvent.SetFxRateOverrideRate(rateValue.text))
                    }
                },
                modifier = modifier.focusRequester(focusRequester),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
        },
    ) {
        IconButton(onClick = { onEvent(SettingsEvent.SaveFxRateOverride) }) {
            Icon(
                painter = painterResource(AppIcon.ic_btn_check),
                contentDescription = stringResource(AppText.save),
                tint = colorScheme.primary,
            )
        }
        IconButton(onClick = { onEvent(SettingsEvent.CancelFxRateOverride) }) {
            Icon(
                painter = painterResource(AppIcon.ic_btn_clear),
                contentDescription = stringResource(AppText.cancel),
            )
        }
    }
}

@Composable
@ExperimentalMaterial3Api
private fun FxRateOverrideEditor(draft: FxRateOverrideDraft, onEvent: (SettingsEvent) -> Unit) {
    val options = remember { PriceFormatter.currencyCodeDropdownList() }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            DropdownSelector(
                label = AppText.settings_fx_override_currency_1,
                options = options,
                selection = GenericDropdownListItem(draft.baseCcy.currencyCode, draft.baseCcy),
                modifier = Modifier.weight(1f),
                onNewValue = { onEvent(SettingsEvent.SetFxRateOverrideBase(it.value as Currency)) },
            )
            DropdownSelector(
                label = AppText.settings_fx_override_currency_2,
                options = options,
                selection = GenericDropdownListItem(draft.targetCcy.currencyCode, draft.targetCcy),
                modifier = Modifier.weight(1f),
                onNewValue = { onEvent(SettingsEvent.SetFxRateOverrideTarget(it.value as Currency)) },
            )
            NumericTextField(
                text = "",
                value = draft.rate,
                onNewValue = { onEvent(SettingsEvent.SetFxRateOverrideRate(it)) },
                modifier = Modifier.weight(1f),
                label = { Text(stringResource(AppText.settings_fx_override_rate), style = Typography.bodySmall) },
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = { onEvent(SettingsEvent.CancelFxRateOverride) }) {
                Text(stringResource(AppText.cancel))
            }
            TextButton(onClick = { onEvent(SettingsEvent.SaveFxRateOverride) }) {
                Text(stringResource(AppText.save))
            }
        }
    }
}

@Preview(showBackground = false)
@ExperimentalMaterial3Api
@Composable
fun SettingsScreenPreview() {
    val usd = Currency.getInstance("USD")
    val eur = Currency.getInstance("EUR")
    WhereIsMyMoneyTheme(darkTheme = false) {
        SettingsScreenContent(
            state = SettingsState(
                fxRateOverrides = listOf(
                    FxRateOverride(id = 1, baseCcy = eur, targetCcy = usd, rate = BigDecimal("0.9").inverseRate()),
                    FxRateOverride(id = 2, baseCcy = usd, targetCcy = eur, rate = BigDecimal("0.9")),
                ),
                fxRateOverrideDraft = FxRateOverrideDraft(
                    id = 2,
                    baseCcy = usd,
                    targetCcy = eur,
                    rate = "0.9",
                    rateOnly = true,
                ),
            ),
            onEvent = {},
            onHolidayCalendar = {},
            onNotificationImport = {},
            onBackup = {},
            onRestore = {},
        )
    }
}
