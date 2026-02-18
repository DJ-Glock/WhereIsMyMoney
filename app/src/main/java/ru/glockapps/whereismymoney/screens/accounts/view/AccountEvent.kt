package ru.glockapps.whereismymoney.screens.accounts.view

import android.content.Context
import de.raphaelebner.roomdatabasebackup.core.RoomBackup
import ru.glockapps.whereismymoney.model.database.entities.Account
import ru.glockapps.whereismymoney.model.database.entities.AccountGroup

sealed interface AccountEvent {
    data class ExpandMinimizeGroup(val accountGroup: AccountGroup) : AccountEvent

    data object OpenScreenContextMenu : AccountEvent
    data object CloseScreenContextMenu : AccountEvent
    data object HideShowArchived : AccountEvent

    data class OpenContextMenu(val accountAndGroup: Pair<Account, AccountGroup>) : AccountEvent
    data object CloseContextMenu : AccountEvent

    data object EnableReorderingMode : AccountEvent
    data object DisableReorderingMode : AccountEvent

    data class SwipeReveal(val account: Account) : AccountEvent
    object SwipeClose : AccountEvent

    data class OpenArchiveAccountConfirmation(val account: Account) : AccountEvent
    data class ReceivedArchiveAccountConfirmation(val account: Account) : AccountEvent
    data object CloseArchiveAccountConfirmation : AccountEvent

    data class OpenUnarchiveAccountConfirmation(val account: Account) : AccountEvent
    data class ReceivedUnarchiveAccountConfirmation(val account: Account) : AccountEvent
    data object CloseUnarchiveAccountConfirmation : AccountEvent

    data class OpenRemoveAccountConfirmation(val account: Account) : AccountEvent
    data class ReceivedRemoveAccountConfirmation(val account: Account) : AccountEvent
    data object CloseRemoveAccountConfirmation : AccountEvent

    data class MoveAccount(val accountDown: Account, val accountUp: Account) : AccountEvent
    data class MoveAccountGroup(val groupDown: AccountGroup, val groupUp: AccountGroup) : AccountEvent

    data class BackupDatabase(val roomBackup: RoomBackup, val appContext: Context) : AccountEvent
    data class RestoreDatabase(val roomBackup: RoomBackup, val appContext: Context) : AccountEvent
}
