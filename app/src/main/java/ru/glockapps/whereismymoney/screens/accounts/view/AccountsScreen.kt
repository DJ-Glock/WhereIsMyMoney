package ru.glockapps.whereismymoney.screens.accounts.view

import android.annotation.SuppressLint
import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import de.raphaelebner.roomdatabasebackup.core.RoomBackup
import ru.glockapps.whereismymoney.common.composable.BasicToolbar
import ru.glockapps.whereismymoney.common.composable.RemoveConfirmationDialog
import ru.glockapps.whereismymoney.common.composable.SimpleConfirmationDialog
import ru.glockapps.whereismymoney.common.composable.swipe.ActionIcon
import ru.glockapps.whereismymoney.common.composable.swipe.SwipeableItemWithActions
import ru.glockapps.whereismymoney.common.models.currency.PriceFormatter
import ru.glockapps.whereismymoney.common.theme.Brown
import ru.glockapps.whereismymoney.common.theme.DarkGreen
import ru.glockapps.whereismymoney.common.theme.DarkRed
import ru.glockapps.whereismymoney.common.theme.Gold
import ru.glockapps.whereismymoney.common.theme.Typography
import ru.glockapps.whereismymoney.common.theme.WhereIsMyMoneyTheme
import ru.glockapps.whereismymoney.main.RoutingNames
import ru.glockapps.whereismymoney.main.navigateOnce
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
fun AccountsScreen(
    navController: NavController,
    roomBackup: RoomBackup,
    appContext: Context,
    viewModel: AccountsViewModel = hiltViewModel()
) {
    val state: AccountsState by viewModel.state.collectAsState()
    val navigateTo = { routingName: RoutingNames -> navController.navigateOnce(routingName) }

    AccountsScreenContent(state, viewModel::onEvent, navigateTo, appContext, roomBackup)
}

@SuppressLint("UnusedMaterial3ScaffoldPaddingParameter", "DiscouragedApi")
@Composable
@ExperimentalMaterial3Api
fun AccountsScreenContent(
    state: AccountsState,
    onEvent: (AccountEvent) -> Unit,
    navigateTo: (RoutingNames) -> Unit,
    appContext: Context?,
    roomBackup: RoomBackup?
) {
    Scaffold {
        Column(modifier = Modifier.fillMaxSize()) {
            val titleName = stringResource(AppText.balance)
            val balance = state.totalBalance
            val balanceFormatted = PriceFormatter.formatPrice(balance, state.settings.defaultCurrency.symbol)
            val title = "$titleName: $balanceFormatted"

            BasicToolbar(title = title, actions = {
                IconButton(onClick = {
                    onEvent(AccountEvent.OpenScreenContextMenu)
                }) {
                    Icon(painterResource(AppIcon.ic_btn_vertical_dots), contentDescription = "")
                }

                if (state.showingScreenContextMenu) {
                    ScreenContextMenu(state, roomBackup!!, onEvent, navigateTo, appContext!!)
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
                        val accounts = (state.accounts[group] ?: emptyList()).sortedBy { it.position }
                        val balance = accounts.sumUpBalance(state.settings.defaultCurrency, state.fxRates)
                        val balanceText = PriceFormatter.formatPrice(balance, PriceFormatter.DEFAULT_CURRENCY.symbol)
                        val textColor = if (balance < 0) Color.Red else colorScheme.primary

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
                                if (state.reorderingMode) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 4.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            painter = painterResource(AppIcon.ic_btn_up),
                                            contentDescription = "",
                                            modifier = Modifier
                                                .size(24.dp)
                                                .clickable(
                                                    onClick = {
                                                        if (group.position > 1 && groups.size > 1) {
                                                            // Position starts from 1, not 0
                                                            val groupDown = groups[group.position - 2]
                                                            onEvent(
                                                                AccountEvent.MoveAccountGroup(
                                                                    groupDown = groupDown,
                                                                    groupUp = group
                                                                )
                                                            )
                                                        }
                                                    }
                                                ),
                                            tint = colorScheme.primary
                                        )

                                        Icon(
                                            painter = painterResource(AppIcon.ic_btn_down),
                                            contentDescription = "",
                                            modifier = Modifier
                                                .size(24.dp)
                                                .clickable(
                                                    onClick = {
                                                        if (group.position < groups.size && groups.size > 1) {
                                                            // Position starts from 1, not 0
                                                            val groupUp = groups[group.position]
                                                            onEvent(
                                                                AccountEvent.MoveAccountGroup(
                                                                    groupDown = group,
                                                                    groupUp = groupUp
                                                                )
                                                            )
                                                        }
                                                    }
                                                ),
                                            tint = colorScheme.primary
                                        )
                                    }
                                }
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
                                AccountsInGroup(state, onEvent, navigateTo, group, accounts)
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
                                            .size(20.dp),
                                        tint = colorScheme.primary,
                                    )
                                }
                            }

                            if (state.showingArchived) {
                                AccountsInGroup(state, onEvent, navigateTo, group, accounts)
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
    accounts: List<Account>
) {
    Column {
        accounts.forEach { account ->
            Card(
                modifier = Modifier
                    .height(IntrinsicSize.Min)
                    .padding(4.dp)
                    .combinedClickable(
                        enabled = true,
                        onLongClick = {
                            onEvent(AccountEvent.OpenContextMenu(Pair(account, group)))
                        },
                        onClick = {
                            navigateTo(RoutingNames.AccountTransactionsScreen(account.id))
                        },
                    ),
                colors = CardDefaults.elevatedCardColors(),
            ) {
                val accountSwiped = account == state.swipedAccount

                SwipeableItemWithActions(
                    modifier = Modifier.fillMaxHeight(),
                    isRevealed = accountSwiped,
                    actions = {
                        if (!account.archived) {
                            ActionIcon(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .width(50.dp),
                                onClick = {
                                    navigateTo(
                                        RoutingNames.AddTransactionForAccountScreen(
                                            accountId = account.id,
                                            transactionType = TransactionType.EXPENSE
                                        )
                                    )
                                    onEvent(AccountEvent.SwipeClose)
                                },
                                backgroundColor = DarkRed,
                                icon = painterResource(AppIcon.ic_btn_expense),
                            )
                            ActionIcon(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .width(50.dp),
                                onClick = {
                                    navigateTo(
                                        RoutingNames.AddTransactionForAccountScreen(
                                            accountId = account.id,
                                            transactionType = TransactionType.INCOME
                                        )
                                    )
                                    onEvent(AccountEvent.SwipeClose)
                                },
                                backgroundColor = DarkGreen,
                                icon = painterResource(AppIcon.ic_btn_income),
                            )
                            ActionIcon(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .width(50.dp),
                                onClick = {
                                    navigateTo(
                                        RoutingNames.AddTransactionForAccountScreen(
                                            accountId = account.id,
                                            transactionType = TransactionType.TRANSFER
                                        )
                                    )
                                    onEvent(AccountEvent.SwipeClose)
                                },
                                backgroundColor = Color.Blue,
                                icon = painterResource(AppIcon.ic_btn_transfer),
                            )
                            ActionIcon(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .width(50.dp),
                                onClick = {
                                    navigateTo(
                                        RoutingNames.AddTransactionForAccountScreen(
                                            accountId = account.id,
                                            transactionType = TransactionType.REFUND
                                        )
                                    )
                                    onEvent(AccountEvent.SwipeClose)
                                },
                                backgroundColor = Gold,
                                icon = painterResource(AppIcon.ic_btn_income),
                            )
                            ActionIcon(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .width(50.dp),
                                onClick = {
                                    navigateTo(
                                        RoutingNames.AddTransactionForAccountScreen(
                                            accountId = account.id,
                                            transactionType = TransactionType.CORRECTION
                                        )
                                    )
                                    onEvent(AccountEvent.SwipeClose)
                                },
                                backgroundColor = Brown,
                                icon = painterResource(AppIcon.ic_btn_edit),
                            )
                        }
                    },
                    onExpanded = { onEvent(AccountEvent.SwipeReveal(account)) },
                    onCollapsed = { onEvent(AccountEvent.SwipeClose) }
                ) {
                    Row(
                        modifier = Modifier.fillMaxHeight(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        if (state.reorderingMode && !account.archived) {
                            Column(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .padding(8.dp),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Icon(
                                    painter = painterResource(AppIcon.ic_btn_up),
                                    contentDescription = "",
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clickable(
                                            onClick = {
                                                if (account.position > 1 && accounts.size > 1) {
                                                    // Position starts from 1, not 0
                                                    val accountDown = accounts[account.position - 2]
                                                    onEvent(
                                                        AccountEvent.MoveAccount(
                                                            accountDown = accountDown,
                                                            accountUp = account
                                                        )
                                                    )
                                                }
                                            }
                                        ),
                                    tint = colorScheme.primary
                                )

                                Icon(
                                    painter = painterResource(AppIcon.ic_btn_down),
                                    contentDescription = "",
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clickable(
                                            onClick = {
                                                if (account.position < accounts.size && accounts.size > 1) {
                                                    // Position starts from 1, not 0
                                                    val accountUp = accounts[account.position]
                                                    onEvent(
                                                        AccountEvent.MoveAccount(
                                                            accountDown = account,
                                                            accountUp = accountUp
                                                        )
                                                    )
                                                }
                                            }
                                        ),
                                    tint = colorScheme.primary
                                )
                            }
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxHeight()
                                .padding(8.dp)
                                .fillMaxWidth(0.15f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            val iconName = account.iconName.ifEmpty { DEFAULT_ACCOUNT_ICON_NAME }
                            val tintColor = when (account.colorLong.compareTo(0) == 0) {
                                true -> LocalContentColor.current
                                false -> account.color
                            }

                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(tintColor),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    painter = painterResource(getResourceId(iconName)),
                                    contentDescription = "",
                                    modifier = Modifier.size(36.dp),
                                )
                            }
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(0.5f),
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                modifier = Modifier.fillMaxWidth(),
                                text = account.name,
                                style = Typography.titleMedium,
                                maxLines = 2
                            )
                            val text = stringResource(account.type.resourceId)
                            Text(
                                modifier = Modifier.fillMaxWidth(),
                                text = text,
                                style = Typography.bodyLarge,
                                maxLines = 1
                            )
                        }

                        Column(
                            Modifier
                                .fillMaxHeight()
                                .padding(end = 8.dp),
                            verticalArrangement = Arrangement.Center
                        ) {
                            val symbol = account.currency.symbol
                            val accBalanceText = PriceFormatter.formatPrice(account.balance, symbol)
                            val balanceTextColor =
                                if (account.balance < 0) DarkRed else colorScheme.primary

                            Text(
                                modifier = Modifier.fillMaxWidth(),
                                text = accBalanceText,
                                color = balanceTextColor,
                                style = Typography.bodyLarge,
                                textAlign = TextAlign.Right,
                                maxLines = 2
                            )

                            if (account.type == AccountType.CREDIT) {
                                val creditLeft = account.creditLeft
                                val creditLeftText = PriceFormatter.formatPrice(creditLeft, symbol)
                                val creditColor = if (creditLeft > 0) DarkGreen else colorScheme.primary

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
                                    .wrapContentSize(Alignment.Center),
                            ) {
                                AccountContextMenu(state = state, onEvent, navigateTo)
                            }
                        }
                    }
                }
            }
        }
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
                reorderingMode = false,
                swipedAccount = Account(1, "N26 Main", Currency.getInstance("EUR"), AccountType.CURRENT),
            ),
            onEvent = {},
            navigateTo = {},
            appContext = null,
            roomBackup = null
        )
    }
}
