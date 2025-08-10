package ru.glockapps.whereismymoney.screens.accounts.child.addedit

import android.annotation.SuppressLint
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.github.skydoves.colorpicker.compose.BrightnessSlider
import com.github.skydoves.colorpicker.compose.ColorEnvelope
import com.github.skydoves.colorpicker.compose.HsvColorPicker
import com.github.skydoves.colorpicker.compose.rememberColorPickerController
import ru.glockapps.cafemanager.common.models.currency.PriceCurrency
import ru.glockapps.cafemanager.common.models.impl.AccountTypeDropdownListItem
import ru.glockapps.cafemanager.common.models.impl.CurrencyDropdownListItem
import ru.glockapps.whereismymoney.common.composable.BasicButton
import ru.glockapps.whereismymoney.common.composable.BasicTextField
import ru.glockapps.whereismymoney.common.composable.BasicToolbar
import ru.glockapps.whereismymoney.common.composable.DropdownSelector
import ru.glockapps.whereismymoney.common.composable.NumericTextField
import ru.glockapps.whereismymoney.common.models.account.AccountType
import ru.glockapps.whereismymoney.common.models.impl.AccountGroupDropdownListItem
import ru.glockapps.whereismymoney.common.theme.Typography
import ru.glockapps.whereismymoney.common.theme.WhereIsMyMoneyTheme
import ru.glockapps.whereismymoney.main.RoutingNames
import ru.glockapps.whereismymoney.main.getResourceId
import ru.glockapps.whereismymoney.model.database.entities.AccountGroup
import ru.glockapps.whereismymoney.model.defaults.Constants.DEFAULT_ACCOUNT_ICON_NAME
import ru.glockapps.whereismymoney.model.defaults.Constants.EMPTY_STRING
import ru.glockapps.whereismymoney.screens.accounts.child.addedit.AddEditAccountViewModel.Companion.ACCOUNT_ICON_NAMES
import java.util.Currency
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

    val navigateTo = { routingName: RoutingNames -> navController.navigate(routingName) }
    AddEditAccountScreenContent(state, viewModel::onEvent, navigateTo)
}

@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("UnusedMaterial3ScaffoldPaddingParameter")
@Composable
fun AddEditAccountScreenContent(
    state: AddEditAccountState,
    onEvent: (AddEditAccountEvent) -> Unit,
    navigateTo: (RoutingNames) -> Unit,
) {
    val focusManager = LocalFocusManager.current
    val colorPickerController = rememberColorPickerController()

    Scaffold {
        Box(modifier = Modifier.background(color = colorScheme.background)) {
            BackHandler { navigateTo(RoutingNames.AccountsScreen) }

            Column(modifier = Modifier.fillMaxSize()) {
                BasicToolbar(title = AppText.accounts_add_new_title)

                Column(modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())) {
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
                                val iconName =
                                    when (state.iconName == EMPTY_STRING) {
                                        true -> DEFAULT_ACCOUNT_ICON_NAME
                                        false -> state.iconName
                                    }

                                val tintColor =
                                    when (state.colorLong.compareTo(0) == 0) {
                                        true -> LocalContentColor.current
                                        false -> Color.fromColorLong(state.colorLong)
                                    }

                                Icon(
                                    painter = painterResource(getResourceId(iconName)),
                                    contentDescription = "",
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clickable(
                                            onClick = {
                                                onEvent(AddEditAccountEvent.OpenCloseImagePicker)
                                            },
                                        ),
                                    tint = tintColor,
                                )
                            }
                        }

                        if (state.showingImagePicker) {
                            val iconColor = Color.fromColorLong(state.colorLong)
                            val iconNames = ACCOUNT_ICON_NAMES

                            LazyRow(modifier = Modifier.padding(horizontal = 8.dp)) {
                                items(iconNames) { iconName ->
                                    Icon(
                                        painter = painterResource(getResourceId(iconName)),
                                        contentDescription = "",
                                        modifier = Modifier
                                            .size(48.dp)
                                            .padding(4.dp)
                                            .clickable(
                                                onClick = {
                                                    onEvent(AddEditAccountEvent.SetIcon(iconName))
                                                },
                                            ),
                                        tint = iconColor,
                                    )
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
                                        .height(300.dp)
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
                                        .padding(32.dp)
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
                        val options = PriceCurrency.dropdownCountryList()
                        DropdownSelector(
                            label = AppText.accounts_add_account_currency,
                            options = options,
                            selection = CurrencyDropdownListItem(state.currency),
                            modifier = Modifier.fillMaxWidth(),
                            onNewValue = { onEvent(AddEditAccountEvent.SetCurrency(it.value as Currency)) },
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
                                navigateTo(RoutingNames.AccountsScreen)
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
                                onEvent(AddEditAccountEvent.SaveAccount)
                                navigateTo(RoutingNames.AccountsScreen)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun AddEditAccountScreenPreview() {
    WhereIsMyMoneyTheme {
        AddEditAccountScreenContent(
            state = AddEditAccountState(),
            onEvent = {},
            navigateTo = {},
        )
    }
}
