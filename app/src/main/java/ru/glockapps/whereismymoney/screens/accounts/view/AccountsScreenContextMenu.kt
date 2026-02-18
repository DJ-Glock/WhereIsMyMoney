package ru.glockapps.whereismymoney.screens.accounts.view

import android.content.Context
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import de.raphaelebner.roomdatabasebackup.core.RoomBackup
import ru.glockapps.whereismymoney.common.ext.restartApplication
import ru.glockapps.whereismymoney.R.string as AppText
import ru.glockapps.whereismymoney.common.theme.Typography
import ru.glockapps.whereismymoney.main.RoutingNames

@Composable
fun ScreenContextMenu(
    state: AccountsState,
    roomBackup: RoomBackup,
    onEvent: (AccountEvent) -> Unit,
    navigateTo: (RoutingNames) -> Unit,
    appContext: Context
) {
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
        if (state.reorderingMode) {
            DropdownMenuItem(
                text = {
                    Text(
                        stringResource(AppText.accounts_context_menu_reorder_finish),
                        style = Typography.labelLarge,
                    )
                },
                onClick = {
                    onEvent(AccountEvent.DisableReorderingMode)
                    onEvent(AccountEvent.CloseScreenContextMenu)
                },
            )
        } else {
            DropdownMenuItem(
                text = {
                    Text(
                        stringResource(AppText.accounts_context_menu_reorder),
                        style = Typography.labelLarge,
                    )
                },
                onClick = {
                    onEvent(AccountEvent.EnableReorderingMode)
                    onEvent(AccountEvent.CloseScreenContextMenu)
                },
            )
        }
        // TODO: Move to settings screen
        DropdownMenuItem(
            text = {
                Text(
                    "Backup database",
                    style = Typography.labelLarge,
                )
            },
            onClick = {
                onEvent(AccountEvent.BackupDatabase(roomBackup = roomBackup, appContext = appContext))
            },
        )
        DropdownMenuItem(
            text = {
                Text(
                    "Restore database",
                    style = Typography.labelLarge,
                )
            },
            onClick = {
                onEvent(AccountEvent.RestoreDatabase(roomBackup = roomBackup, appContext = appContext))
            },
        )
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
