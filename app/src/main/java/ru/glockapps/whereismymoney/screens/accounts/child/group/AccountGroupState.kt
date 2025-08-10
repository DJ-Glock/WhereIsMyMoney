package ru.glockapps.whereismymoney.screens.accounts.child.group

import ru.glockapps.whereismymoney.model.database.entities.AccountGroup

data class AccountGroupState(
    val accountGroups: List<AccountGroup> = emptyList(),
    val activeAccountGroups: List<AccountGroup> = emptyList(),
    val selectedGroup: AccountGroup? = null,

    val showingContextMenu: Boolean = false,
    val showingAddNewGroupDialog: Boolean = false,
    val showingRenameGroupDialog: Boolean = false,
    val showingRemoveGroupDialog: Boolean = false,
)
