package ru.glockapps.whereismymoney.screens.accounts

import android.annotation.SuppressLint
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import ru.glockapps.cafemanager.common.models.currency.PriceCurrency
import ru.glockapps.whereismymoney.common.composable.BasicToolbar
import ru.glockapps.whereismymoney.common.composable.RemoveConfirmationDialog
import ru.glockapps.whereismymoney.common.composable.SimpleConfirmationDialog
import ru.glockapps.whereismymoney.common.composable.swipe.ActionIcon
import ru.glockapps.whereismymoney.common.composable.swipe.SwipeableItemWithActions
import ru.glockapps.whereismymoney.common.theme.DarkGreen
import ru.glockapps.whereismymoney.common.theme.Typography
import ru.glockapps.whereismymoney.common.theme.WhereIsMyMoneyTheme
import ru.glockapps.whereismymoney.main.RoutingNames
import ru.glockapps.whereismymoney.main.getResourceId
import ru.glockapps.whereismymoney.model.database.entities.Account
import ru.glockapps.whereismymoney.model.database.entities.AccountGroup
import ru.glockapps.whereismymoney.model.database.entities.sumUpBalance
import ru.glockapps.whereismymoney.model.defaults.AccountIcons.DEFAULT_ACCOUNT_ICON_NAME
import ru.glockapps.whereismymoney.model.enums.account.AccountType
import ru.glockapps.whereismymoney.model.enums.transaction.TransactionType
import java.time.LocalDateTime
import java.util.Currency
import ru.glockapps.whereismymoney.R.drawable as AppIcon
import ru.glockapps.whereismymoney.R.string as AppText

@Composable
@ExperimentalMaterial3Api
fun AccountsScreen(navController: NavController, viewModel: AccountsViewModel = hiltViewModel()) {
    val state: AccountsState by viewModel.state.collectAsState()
    val navigateTo = { routingName: RoutingNames -> navController.navigate(routingName) }

    AccountsScreenContent(state, viewModel::onEvent, navigateTo)
}

@SuppressLint("UnusedMaterial3ScaffoldPaddingParameter", "DiscouragedApi")
@Composable
@ExperimentalMaterial3Api
fun AccountsScreenContent(state: AccountsState, onEvent: (AccountEvent) -> Unit, navigateTo: (RoutingNames) -> Unit) {
    Scaffold {
        Column(modifier = Modifier.fillMaxSize()) {
            BasicToolbar(title = AppText.accounts, actions = {
                IconButton(onClick = {
                    onEvent(AccountEvent.OpenScreenContextMenu)
                }) {
                    Icon(painterResource(AppIcon.ic_btn_vertical_dots), contentDescription = "")
                }

                if (state.showingScreenContextMenu) {
                    ScreenContextMenu(state, onEvent, navigateTo)
                }
            })

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val groups = state.accounts.keys.toList().sortedBy { it.position }
                    groups.forEach { group ->
                        val accounts = state.accounts[group] ?: emptyList()
                        val balance = accounts.sumUpBalance()
                        val balanceText = PriceCurrency.formatPrice(balance, PriceCurrency.DEFAULT_CURRENCY.symbol)
                        val textColor = if (balance < 0) Color.Red else Color.Unspecified

                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(
                                    enabled = true,
                                    onClick = {
                                        onEvent(AccountEvent.ExpandMinimizeGroup(group))
                                    },
                                ),
                        ) {
                            Row(
                                modifier = Modifier.padding(8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.fillMaxWidth(0.7F)) {
                                    Text(
                                        text = group.name,
                                        style = Typography.titleMedium,
                                    )
                                }
                                Column {
                                    Text(
                                        modifier = Modifier.fillMaxWidth(),
                                        text = balanceText,
                                        color = textColor,
                                        textAlign = TextAlign.Right,
                                        style = Typography.titleMedium,
                                    )
                                }
                            }

                            if (!group.minimized) {
                                accounts.forEach { account ->
                                    AccountsInGroup(state, onEvent, navigateTo, group, account)
                                }
                            }
                        }
                    }
                }

                if (state.archivedAccountsExist) {
                    Column(
                        modifier = Modifier.fillMaxHeight(),
                        verticalArrangement = Arrangement.Bottom
                    ) {
                        val group = AccountGroup(0, stringResource(AppText.archive), Int.MAX_VALUE, false)
                        val accounts = state.archivedAccounts.sortedBy { it.name }

                        Card(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .padding(8.dp)
                                    .clickable(
                                        onClick = {
                                            onEvent(AccountEvent.HideShowArchived)
                                        }
                                    ),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.fillMaxWidth(0.5F)) {
                                    Text(
                                        text = group.name,
                                        style = Typography.titleMedium,
                                    )
                                }
                                Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
                                    val icon = when (state.showingArchived) {
                                        true -> AppIcon.ic_btn_expand_down
                                        false -> AppIcon.ic_btn_expand_up
                                    }

                                    Icon(
                                        painter = painterResource(icon),
                                        contentDescription = "",
                                        modifier = Modifier
                                            .size(32.dp),
                                        tint = Color.Unspecified,
                                    )
                                }
                            }

                            if (state.showingArchived) {
                                accounts.forEach { account ->
                                    AccountsInGroup(state, onEvent, navigateTo, group, account)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (state.archivingAccount) {
        SimpleConfirmationDialog(
            title = stringResource(AppText.accounts_archive_title),
            description = stringResource(AppText.accounts_archive_description),
            onDismissRequest = {
                onEvent(AccountEvent.CloseArchiveAccountConfirmation)
            },
            onConfirmation = {
                state.selectedAccount?.let { selectedAccount ->
                    onEvent(AccountEvent.ReceivedArchiveAccountConfirmation(account = selectedAccount))
                }
            },
        )
    }

    if (state.unarchivingAccount) {
        SimpleConfirmationDialog(
            title = stringResource(AppText.accounts_unarchive_title),
            description = stringResource(AppText.accounts_unarchive_description),
            onDismissRequest = {
                onEvent(AccountEvent.CloseUnarchiveAccountConfirmation)
            },
            onConfirmation = {
                state.selectedAccount?.let { selectedAccount ->
                    onEvent(AccountEvent.ReceivedUnarchiveAccountConfirmation(account = selectedAccount))
                }
            },
        )
    }

    if (state.removingAccount) {
        RemoveConfirmationDialog(
            title = stringResource(AppText.accounts_remove_title),
            description = stringResource(AppText.accounts_remove_description),
            onDismissRequest = {
                onEvent(AccountEvent.CloseRemoveAccountConfirmation)
            },
            onConfirmation = {
                state.selectedAccount?.let { selectedAccount ->
                    onEvent(AccountEvent.ReceivedRemoveAccountConfirmation(account = selectedAccount))
                }
            },
        )
    }
}

@Composable
fun AccountsInGroup(
    state: AccountsState,
    onEvent: (AccountEvent) -> Unit,
    navigateTo: (RoutingNames) -> Unit,
    group: AccountGroup,
    account: Account,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(4.dp)
            .combinedClickable(
                enabled = true,
                onLongClick = {
                    onEvent(AccountEvent.OpenContextMenu(Pair(account, group)))
                },
                onClick = {
//                    navigateTo(RoutingNames.AccountTransactionsScreen(account))
                },
            ),
        colors = CardDefaults.elevatedCardColors(),
    ) {
        val accountSwiped = account == state.swipedAccount

        SwipeableItemWithActions(
            isRevealed = accountSwiped,
            modifier = Modifier.fillMaxHeight(),
            actions = {
                ActionIcon(
                    modifier = Modifier.fillMaxHeight(),
                    onClick = {
                        navigateTo(RoutingNames.AddTransactionForAccountScreen(
                            accountId = account.id,
                            transactionType = TransactionType.EXPENSE)
                        )
                        onEvent(AccountEvent.SwipeClose)
                    },
                    backgroundColor = Color.Red,
                    icon = painterResource(AppIcon.ic_btn_expense),
                )
                ActionIcon(
                    modifier = Modifier.fillMaxHeight(),
                    onClick = {
                        navigateTo(RoutingNames.AddTransactionForAccountScreen(
                            accountId = account.id,
                            transactionType = TransactionType.INCOME)
                        )
                        onEvent(AccountEvent.SwipeClose)
                    },
                    backgroundColor = DarkGreen,
                    icon = painterResource(AppIcon.ic_btn_income),
                )
                ActionIcon(
                    modifier = Modifier.fillMaxHeight(),
                    onClick = {
                        navigateTo(RoutingNames.AddTransactionForAccountScreen(
                            accountId = account.id,
                            transactionType = TransactionType.TRANSFER)
                        )
                        onEvent(AccountEvent.SwipeClose)
                    },
                    backgroundColor = Color.Blue,
                    icon = painterResource(AppIcon.ic_btn_transfer),
                )
            },
            onExpanded = { onEvent(AccountEvent.SwipeReveal(account)) },
            onCollapsed = { onEvent(AccountEvent.SwipeClose) }
        ) {
            Row(
                modifier = Modifier.fillMaxHeight(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(0.15f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    val iconName = account.iconName.ifEmpty { DEFAULT_ACCOUNT_ICON_NAME }
                    val tintColor = when (account.colorLong.compareTo(0) == 0) {
                        true -> LocalContentColor.current
                        false -> account.color
                    }

                    Icon(
                        painter = painterResource(getResourceId(iconName)),
                        contentDescription = "",
                        modifier = Modifier.size(40.dp),
                        tint = tintColor,
                    )
                }
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(0.7f),
                    verticalArrangement = Arrangement.Center
                ) {
                    Row(Modifier.fillMaxWidth()) {
                        Text(
                            text = account.name,
                            style = Typography.titleMedium,
                        )
                    }
                    Row(Modifier.fillMaxWidth()) {
                        val text = stringResource(account.type.resourceId)
                        Text(
                            modifier = Modifier.fillMaxWidth(),
                            text = text,
                            style = Typography.bodyLarge,
                        )
                    }
                }

                Column(
                    Modifier
                        .fillMaxHeight()
                        .padding(end = 8.dp),
                    verticalArrangement = Arrangement.Center
                ) {
                    val symbol = account.currency.symbol
                    val accBalanceText = PriceCurrency.formatPrice(account.balance, symbol)
                    val balanceTextColor =
                        if (account.balance < 0) Color.Red else Color.Unspecified

                    Text(
                        modifier = Modifier.fillMaxWidth(),
                        text = accBalanceText,
                        color = balanceTextColor,
                        style = Typography.titleMedium,
                        textAlign = TextAlign.Right,
                    )

                    if (account.type == AccountType.CREDIT) {
                        val creditLeft = account.creditLeft
                        val creditLeftText = PriceCurrency.formatPrice(creditLeft, symbol)
                        val creditColor = if (creditLeft > 0) DarkGreen else Color.Unspecified

                        Text(
                            modifier = Modifier.fillMaxWidth(),
                            text = creditLeftText,
                            color = creditColor,
                            style = Typography.bodyLarge,
                            textAlign = TextAlign.Right,
                        )
                    }
                }

                if (state.showingContextMenu && account == state.selectedAccount) {
                    Box(
                        modifier = Modifier
//                            .fillMaxSize()
                            .wrapContentSize(Alignment.Center),
                    ) {
                        AccountContextMenu(state = state, onEvent, navigateTo)
                    }
                }
            }
        }
    }
}

@Composable
fun AccountContextMenu(state: AccountsState, onEvent: (AccountEvent) -> Unit, navigateTo: (RoutingNames) -> Unit) {
    DropdownMenu(
        expanded = state.showingContextMenu,
        onDismissRequest = { onEvent(AccountEvent.CloseContextMenu) },
    ) {
        state.selectedAccount?.let { selectedAccount ->
            DropdownMenuItem(
                text = {
                    Text(
                        stringResource(AppText.accounts_context_menu_edit),
                        style = Typography.labelLarge,
                    )
                },
                onClick = {
                    navigateTo(RoutingNames.EditAccountScreen(selectedAccount.id))
                    onEvent(AccountEvent.CloseContextMenu)
                },
            )
            if (selectedAccount.archived) {
                DropdownMenuItem(
                    text = {
                        Text(
                            stringResource(AppText.context_menu_unarchive),
                            style = Typography.labelLarge,
                        )
                    },
                    onClick = {
                        onEvent(AccountEvent.OpenUnarchiveAccountConfirmation(account = selectedAccount))
                        onEvent(AccountEvent.CloseContextMenu)
                    },
                )
            } else {
                DropdownMenuItem(
                    text = {
                        Text(
                            stringResource(AppText.context_menu_archive),
                            style = Typography.labelLarge,
                        )
                    },
                    onClick = {
                        onEvent(AccountEvent.OpenArchiveAccountConfirmation(account = selectedAccount))
                        onEvent(AccountEvent.CloseContextMenu)
                    },
                )
            }
            HorizontalDivider()
            DropdownMenuItem(
                text = {
                    Text(
                        stringResource(AppText.context_menu_remove),
                        style = Typography.labelLarge,
                        color = Color.Red,
                    )
                },
                onClick = {
                    onEvent(AccountEvent.OpenRemoveAccountConfirmation(account = selectedAccount))
                    onEvent(AccountEvent.CloseContextMenu)
                },
            )
        }
    }
}

@Composable
fun ScreenContextMenu(state: AccountsState, onEvent: (AccountEvent) -> Unit, navigateTo: (RoutingNames) -> Unit) {
    DropdownMenu(
        expanded = state.showingScreenContextMenu,
        onDismissRequest = { onEvent(AccountEvent.CloseScreenContextMenu) },
    ) {
        DropdownMenuItem(
            text = {
                Text(
                    stringResource(AppText.accounts_add_new_title),
                    style = Typography.labelLarge,
                )
            },
            onClick = {
                navigateTo(RoutingNames.AddAccountScreen)
                onEvent(AccountEvent.CloseScreenContextMenu)
            },
        )
        DropdownMenuItem(
            text = {
                Text(
                    stringResource(AppText.accounts_context_menu_change_groups),
                    style = Typography.labelLarge,
                )
            },
            onClick = {
                navigateTo(RoutingNames.AccountGroupsScreen)
                onEvent(AccountEvent.CloseScreenContextMenu)
            },
        )
        DropdownMenuItem(
            text = {
                Text(
                    stringResource(AppText.accounts_context_menu_reorder),
                    style = Typography.labelLarge,
                )
            },
            onClick = {
                // TODO: Enter reordering mode
                // onEvent(AccountEvent.CloseScreenContextMenu)
            },
        )
    }
}

@Preview(showBackground = false)
@ExperimentalMaterial3Api
@Composable
fun AccountsScreenPreview() {
    WhereIsMyMoneyTheme(darkTheme = false) {
        AccountsScreenContent(
            state = AccountsState(
                accounts = mapOf(
                    AccountGroup() to listOf(
                        Account(0, "Wallet", Currency.getInstance("EUR"), AccountType.CURRENT),
                    ),
                    AccountGroup(1, "N26", 2, false) to listOf(
                        Account(1, "N26 Main", Currency.getInstance("EUR"), AccountType.CURRENT),
                        Account(2, "N26 Payments", Currency.getInstance("EUR"), AccountType.CURRENT),
                    ),
                    AccountGroup(2, "DB", 3, true) to listOf(
                        Account(
                            2, "DB MC", Currency.getInstance("EUR"), AccountType.CREDIT, 100.0, 200.0, 2500.0,
                            LocalDateTime.now(), null, false, 2, 4, "", 0,
                        ),
                    ),
                ),
                archivedAccounts = listOf(
                    Account(
                        4, "DB MC old", Currency.getInstance("EUR"), AccountType.CREDIT, 0.0, -1000.0, 1000.0,
                        LocalDateTime.now(), LocalDateTime.now(), false, 2, 5, "", 0,
                    ),
                    Account(
                        5, "DB MC old 1", Currency.getInstance("EUR"), AccountType.CREDIT, 0.0, -1000.0, 1000.0,
                        LocalDateTime.now(), LocalDateTime.now(), false, 2, 5, "", 0,
                    ),
                ),
                selectedAccount = Account(
                    2, "DB MC", Currency.getInstance("EUR"), AccountType.CREDIT, 0.0, 100.0, 2500.0,
                    LocalDateTime.now(), null, false, 2, 4, "", 0,
                ),
                showingContextMenu = false,
                showingArchived = true,
                swipedAccount = Account(2, "N26 Payments", Currency.getInstance("EUR"), AccountType.CURRENT),
            ),
            onEvent = {},
            navigateTo = {},
        )
    }
}
