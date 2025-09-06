package ru.glockapps.whereismymoney.screens.accounts.child.group

import ru.glockapps.whereismymoney.model.database.entities.AccountGroup

sealed interface AccountGroupEvent {
    data class OpenContextMenu(val accountGroup: AccountGroup) : AccountGroupEvent
    data object CloseContextMenu : AccountGroupEvent

    data object OpenAddNewGroupDialog : AccountGroupEvent
    data object CloseAddNewGroupDialog : AccountGroupEvent
    data class OpenRenameGroupDialog(val accountGroup: AccountGroup) : AccountGroupEvent
    data object CloseRenameGroupDialog : AccountGroupEvent
    data class OpenRemoveGroupDialog(val accountGroup: AccountGroup) : AccountGroupEvent
    data object CloseRemoveGroupDialog : AccountGroupEvent

    data class AddedNewGroup(val accountGroupName: String) : AccountGroupEvent
    data class ConfirmedGroupRemoval(val accountGroup: AccountGroup) : AccountGroupEvent
    data class RenamedGroup(val accountGroup: AccountGroup, val newName: String) : AccountGroupEvent
}
