package ru.glockapps.whereismymoney.screens.accounts.child.group

import android.annotation.SuppressLint
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import androidx.compose.material3.MaterialTheme.colorScheme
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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import ru.glockapps.whereismymoney.common.composable.BasicToolbar
import ru.glockapps.whereismymoney.common.composable.SimpleConfirmationDialog
import ru.glockapps.whereismymoney.common.composable.SimpleInputStringDialog
import ru.glockapps.whereismymoney.common.theme.Typography
import ru.glockapps.whereismymoney.common.theme.WhereIsMyMoneyTheme
import ru.glockapps.whereismymoney.main.RoutingNames
import ru.glockapps.whereismymoney.model.database.entities.AccountGroup
import ru.glockapps.whereismymoney.screens.accounts.AccountGroupEvent
import ru.glockapps.whereismymoney.R.drawable as AppIcon
import ru.glockapps.whereismymoney.R.string as AppText

@SuppressLint("UnusedMaterial3ScaffoldPaddingParameter")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountGroupsScreen(navController: NavController, viewModel: AccountGroupViewModel = hiltViewModel()) {
    val state: AccountGroupState by viewModel.state.collectAsState()
    val navigateTo = { routingName: RoutingNames -> navController.navigate(routingName) }

    AccountGroupsScreenContent(state, viewModel::onEvent, navigateTo = navigateTo)
}

@SuppressLint("UnusedMaterial3ScaffoldPaddingParameter")
@Composable
fun AccountGroupsScreenContent(
    state: AccountGroupState,
    onEvent: (AccountGroupEvent) -> Unit,
    navigateTo: (RoutingNames) -> Unit,
) {
    Scaffold {
        Box(modifier = Modifier.background(color = colorScheme.background)) {
            BackHandler {
                navigateTo(RoutingNames.AccountsScreen)
            }

            Column(modifier = Modifier.fillMaxSize()) {
                BasicToolbar(title = AppText.account_group_title, actions = {
                    IconButton(onClick = {
                        onEvent(AccountGroupEvent.OpenAddNewGroupDialog)
                    }) {
                        Icon(painterResource(AppIcon.ic_plus), contentDescription = "")
                    }
                })

                Column(modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())) {
                    state.accountGroups.filter { it.id != 0 }.sortedBy { it.name }.forEach { accountGroup ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(4.dp)
                                .clickable(
                                    onClick = {
                                        onEvent(AccountGroupEvent.OpenContextMenu(accountGroup))
                                    },
                                ),
                            colors = CardDefaults.elevatedCardColors(),
                        ) {
                            Row(modifier = Modifier.padding(8.dp)) {
                                Text(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(8.dp),
                                    text = accountGroup.name,
                                    style = Typography.titleMedium,
                                )

                                if (state.selectedGroup == accountGroup && state.showingContextMenu) {
                                    Box(modifier = Modifier.wrapContentSize(Alignment.Center)) {
                                        AccountGroupContextMenu(state = state, onEvent)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (state.showingAddNewGroupDialog) {
        SimpleInputStringDialog(
            title = stringResource(AppText.account_group_add_account_group_title),
            placeholder = "",
            onDismissRequest = { onEvent(AccountGroupEvent.CloseAddNewGroupDialog) },
            onConfirmation = {
                onEvent(AccountGroupEvent.AddedNewGroup(it))
            },
        )
    }

    if (state.showingRenameGroupDialog) {
        state.selectedGroup?.let { selectedGroup ->
            SimpleInputStringDialog(
                title = stringResource(AppText.account_group_edit_account_group_title),
                placeholder = "",
                originalValue = selectedGroup.name,
                onDismissRequest = {
                    onEvent(AccountGroupEvent.CloseRenameGroupDialog)
                },
                onConfirmation = {
                    onEvent(AccountGroupEvent.RenamedGroup(selectedGroup, it))
                },
            )
        }
    }

    if (state.showingRemoveGroupDialog) {
        SimpleConfirmationDialog(
            title = stringResource(AppText.account_group_remove_title),
            description = stringResource(AppText.account_group_remove_description),
            onDismissRequest = {
                onEvent(AccountGroupEvent.CloseRemoveGroupDialog)
            },
            onConfirmation = {
                state.selectedGroup?.let { selectedGroup ->
                    onEvent(AccountGroupEvent.ConfirmedGroupRemoval(selectedGroup))
                }
            },
        )
    }
}

@Composable
fun AccountGroupContextMenu(state: AccountGroupState, onEvent: (AccountGroupEvent) -> Unit) {
    DropdownMenu(
        expanded = state.showingContextMenu,
        onDismissRequest = { onEvent(AccountGroupEvent.CloseContextMenu) },
    ) {
        DropdownMenuItem(
            text = {
                Text(
                    stringResource(AppText.accounts_context_menu_edit),
                    style = Typography.labelLarge,
                )
            },
            onClick = {
                state.selectedGroup?.let { selectedGroup ->
                    onEvent(AccountGroupEvent.OpenRenameGroupDialog(selectedGroup))
                }
                onEvent(AccountGroupEvent.CloseContextMenu)
            },
        )
        HorizontalDivider()
        DropdownMenuItem(
            text = {
                Text(
                    stringResource(AppText.accounts_context_menu_remove),
                    style = Typography.labelLarge,
                    color = Color.Red,
                )
            },
            onClick = {
                state.selectedGroup?.let { selectedGroup ->
                    onEvent(AccountGroupEvent.OpenRemoveGroupDialog(selectedGroup))
                }
                onEvent(AccountGroupEvent.CloseContextMenu)
            },
        )
    }
}

@Preview(showBackground = true)
@Composable
fun AccountGroupsPopupPreview() {
    WhereIsMyMoneyTheme {
        AccountGroupsScreenContent(
            state = AccountGroupState(
                accountGroups = listOf(
                    AccountGroup(1, "DB", 0),
                    AccountGroup(2, "N26", 0),
                    AccountGroup(3, "Cash", 0),
                    AccountGroup(4, "Paypal", 0),
                    AccountGroup(5, "Revolut", 0),
                ),
                showingContextMenu = true,
                selectedGroup = AccountGroup(3, "Cash", 0),
            ),
            onEvent = {},
            navigateTo = {},
        )
    }
}
