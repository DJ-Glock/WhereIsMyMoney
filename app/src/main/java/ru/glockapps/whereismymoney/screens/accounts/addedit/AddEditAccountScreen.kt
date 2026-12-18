package ru.glockapps.whereismymoney.screens.accounts.addedit

import android.annotation.SuppressLint
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.fromColorLong
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import com.github.skydoves.colorpicker.compose.BrightnessSlider
import com.github.skydoves.colorpicker.compose.ColorEnvelope
import com.github.skydoves.colorpicker.compose.HsvColorPicker
import com.github.skydoves.colorpicker.compose.rememberColorPickerController
import ru.glockapps.whereismymoney.common.models.currency.PriceFormatter
import ru.glockapps.whereismymoney.common.models.impl.AccountTypeDropdownListItem
import ru.glockapps.whereismymoney.common.models.impl.CurrencyDropdownListItem
import ru.glockapps.whereismymoney.common.composable.BasicButton
import ru.glockapps.whereismymoney.common.composable.BasicTextField
import ru.glockapps.whereismymoney.common.composable.BasicToolbar
import ru.glockapps.whereismymoney.common.composable.DropdownSelector
import ru.glockapps.whereismymoney.common.composable.NumericTextField
import ru.glockapps.whereismymoney.common.models.impl.AccountGroupDropdownListItem
import ru.glockapps.whereismymoney.common.models.impl.GenericDropdownListItem
import ru.glockapps.whereismymoney.common.theme.Typography
import ru.glockapps.whereismymoney.common.theme.WhereIsMyMoneyTheme
import ru.glockapps.whereismymoney.main.RoutingNames
import ru.glockapps.whereismymoney.main.navigateUpOnce
import ru.glockapps.whereismymoney.main.getResourceId
import ru.glockapps.whereismymoney.model.database.entities.AccountGroup
import ru.glockapps.whereismymoney.model.defaults.AccountIcons.ACCOUNT_ICON_NAMES
import ru.glockapps.whereismymoney.model.defaults.AccountIcons.DEFAULT_ACCOUNT_ICON_NAME
import ru.glockapps.whereismymoney.model.enums.account.AccountType
import java.text.Collator
import java.util.Currency
import java.util.Locale
import ru.glockapps.whereismymoney.R.string as AppText

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditAccountScreen(
    navController: NavController,
    viewModel: AddEditAccountViewModel = hiltViewModel(),
    editedAccountData: RoutingNames.EditAccountScreen? = null,
) {
    val state: AddEditAccountState by viewModel.state.collectAsState()
    var viewLoaded by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (!viewLoaded) {
            if (editedAccountData != null) {
                viewModel.onEvent(
                    AddEditAccountEvent.SetEditingAccount(editedAccountData.accountId),
                )
            } else {
                viewModel.onEvent(AddEditAccountEvent.SetAddingAccount)
            }
            viewLoaded = true
        }
    }


    val navigateUp = { navController.navigateUpOnce() }
    AddEditAccountScreenContent(state, viewModel::onEvent, navigateUp)
}

@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("UnusedMaterial3ScaffoldPaddingParameter")
@Composable
fun AddEditAccountScreenContent(
    state: AddEditAccountState,
    onEvent: (AddEditAccountEvent) -> Unit,
    navigateUp: () -> Boolean,
) {
    val focusManager = LocalFocusManager.current
    val colorPickerController = rememberColorPickerController()

    Scaffold {
        Box(modifier = Modifier.background(color = colorScheme.background)) {
            BackHandler { navigateUp() }

            Column(modifier = Modifier.fillMaxSize()) {
                BasicToolbar(title = AppText.accounts_add_new_title)

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                ) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp),
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.fillMaxWidth(0.85f)) {
                                BasicTextField(
                                    text = "",
                                    value = TextFieldValue(state.accountName),
                                    onNewValue = { onEvent(AddEditAccountEvent.SetName(it)) },
                                    modifier = Modifier.fillMaxWidth(),
                                    label = { Text(stringResource(AppText.accounts_add_account_name)) },
                                )
                            }
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                val iconName = state.iconName.ifEmpty { DEFAULT_ACCOUNT_ICON_NAME }
                                val tintColor =
                                    when (state.colorLong.compareTo(0) == 0) {
                                        true -> LocalContentColor.current
                                        false -> Color.fromColorLong(state.colorLong)
                                    }

                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(tintColor)
                                        .clickable(
                                            onClick = {
                                                onEvent(AddEditAccountEvent.OpenCloseImagePicker)
                                            },
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Image(
                                        painter = painterResource(getResourceId(iconName)),
                                        contentDescription = "",
                                        modifier = Modifier.size(36.dp),
                                    )
                                }
                            }
                        }

                        if (state.showingImagePicker) {
                            val iconColor = Color.fromColorLong(state.colorLong)
                            val iconNames = ACCOUNT_ICON_NAMES

                            LazyRow(modifier = Modifier.padding(horizontal = 8.dp)) {
                                items(iconNames) { iconName ->
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(CircleShape)
                                            .background(iconColor)
                                            .clickable(
                                                onClick = {
                                                    onEvent(AddEditAccountEvent.SetIcon(iconName))
                                                },
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Image(
                                            painter = painterResource(getResourceId(iconName)),
                                            contentDescription = "",
                                            modifier = Modifier.size(36.dp),
                                        )
                                    }
                                }
                            }

                            LazyRow(modifier = Modifier.padding(horizontal = 8.dp)) {
                                items(state.usedColors) { color ->
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(RectangleShape)
                                            .background(color)
                                            .padding(8.dp)
                                            .clickable(
                                                onClick = {
                                                    onEvent(AddEditAccountEvent.SetColor(color))
                                                }
                                            )
                                    )
                                }
                            }

                            Column(modifier = Modifier.fillMaxWidth()) {
                                HsvColorPicker(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .width(200.dp)
                                        .height(200.dp)
                                        .padding(8.dp),
                                    controller = colorPickerController,
                                    initialColor = iconColor,
                                    onColorChanged = { colorEnvelope: ColorEnvelope ->
                                        onEvent(AddEditAccountEvent.SetColor(colorEnvelope.color))
                                    },
                                )
                                BrightnessSlider(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(8.dp)
                                        .height(35.dp),
                                    initialColor = iconColor,
                                    controller = colorPickerController,
                                )
                            }
                        }
                    }

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp),
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        val options = AccountType.entries.map { entry ->
                            val localizedKey = stringResource(entry.resourceId)
                            AccountTypeDropdownListItem(localizedKey, entry)
                        }
                        DropdownSelector(
                            label = AppText.accounts_add_account_type,
                            options = options,
                            selection = AccountTypeDropdownListItem(
                                stringResource(state.accountType.resourceId),
                                state.accountType,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                            onNewValue = { onEvent(AddEditAccountEvent.SetType(it.value as AccountType)) },
                        )
                    }

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp),
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        val options = PriceFormatter.dropdownCountryList()
                        DropdownSelector(
                            label = AppText.accounts_add_account_currency,
                            options = options,
                            selection = CurrencyDropdownListItem(state.currency),
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !state.currencyLocked,
                            onNewValue = { onEvent(AddEditAccountEvent.SetCurrency(it.value as Currency)) },
                        )

                        if (state.currencyLocked) {
                            Text(
                                text = stringResource(AppText.accounts_add_account_currency_locked),
                                style = Typography.bodySmall,
                                modifier = Modifier.padding(8.dp),
                            )
                        }
                    }

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp),
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        val locale = LocalConfiguration.current.locales[0]
                        val unset = stringResource(AppText.accounts_add_account_country_unset)
                        val countries = remember(locale, unset) { countryOptions(locale, unset) }
                        val menu = remember(countries, state.usedCountryCodes) {
                            groupCountryOptions(countries, state.usedCountryCodes)
                        }
                        DropdownSelector(
                            label = AppText.accounts_add_account_country,
                            options = menu.options,
                            dividerBeforeIndex = menu.dividerBeforeIndex,
                            selection = countries.firstOrNull { it.value == state.countryCode } ?: countries.first(),
                            modifier = Modifier.fillMaxWidth(),
                            onNewValue = {
                                onEvent(AddEditAccountEvent.SetCountry((it.value as String).ifEmpty { null }))
                            },
                        )
                    }

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp),
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        val enabled = state.editingAccount.not()
                        NumericTextField(
                            text = "",
                            value = state.balance,
                            onNewValue = { onEvent(AddEditAccountEvent.SetBalance(it)) },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text(stringResource(AppText.accounts_add_account_balance)) },
                            enabled = enabled,
                        )
                    }

                    if (state.accountType == AccountType.CREDIT) {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(4.dp),
                            shape = RoundedCornerShape(8.dp),
                        ) {
                            NumericTextField(
                                text = "",
                                value = state.creditLimit,
                                onNewValue = { onEvent(AddEditAccountEvent.SetCreditLimit(it)) },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text(stringResource(AppText.accounts_add_account_credit_limit)) },
                            )
                        }
                    }

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp),
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                        ) {
                            Column(Modifier.fillMaxWidth(0.85f)) {
                                Text(
                                    stringResource(AppText.accounts_add_account_hidden),
                                    style = Typography.bodyLarge,
                                )
                            }
                            Column {
                                Switch(
                                    checked = state.hidden,
                                    onCheckedChange = { onEvent(AddEditAccountEvent.SetHidden(it)) },
                                    modifier = Modifier,
                                )
                            }
                        }
                    }

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp),
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                DropdownSelector(
                                    label = AppText.account_group,
                                    options = state.accountGroupsDropdownList,
                                    selection = AccountGroupDropdownListItem(state.accountGroup),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    onEvent(AddEditAccountEvent.SetGroup(it.value as AccountGroup))
                                }
                            }
                        }
                    }

                    Row {
                        Column(modifier = Modifier.fillMaxWidth(0.5f)) {
                            BasicButton(
                                text = AppText.cancel,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(8.dp),
                            ) {
                                focusManager.clearFocus()
                                navigateUp()
                            }
                        }
                        Column {
                            BasicButton(
                                text = AppText.save,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(8.dp),
                            ) {
                                focusManager.clearFocus()
                                onEvent(AddEditAccountEvent.SaveAccount(navigateUp))
                            }
                        }
                    }
                }
            }
        }
    }
}

internal fun countryOptions(locale: Locale, unset: String): List<GenericDropdownListItem> {
    val language = if (locale.language == "ru") locale else Locale.ENGLISH
    val collator = Collator.getInstance(language)
    val countries = Locale.getISOCountries().map { code ->
        val name = Locale.Builder().setRegion(code).build().getDisplayCountry(language)
        GenericDropdownListItem(name, code)
    }.sortedWith(compareBy(collator) { it.key })
    return listOf(GenericDropdownListItem(unset, "")) + countries
}

internal data class CountryMenu(
    val options: List<GenericDropdownListItem>,
    val dividerBeforeIndex: Int? = null,
)

internal fun groupCountryOptions(
    countries: List<GenericDropdownListItem>,
    usedCodes: Set<String>,
): CountryMenu {
    if (usedCodes.isEmpty()) return CountryMenu(countries)

    val unset = countries.first()
    val (used, others) = countries.drop(1).partition { it.value as String in usedCodes }
    if (used.isEmpty() || others.isEmpty()) return CountryMenu(countries)

    return CountryMenu(listOf(unset) + used + others, dividerBeforeIndex = 1 + used.size)
}

@Preview(showBackground = true)
@Composable
fun AddEditAccountScreenPreview() {
    WhereIsMyMoneyTheme {
        AddEditAccountScreenContent(
            state = AddEditAccountState(),
            onEvent = {},
            navigateUp = { -> true },
        )
    }
}
