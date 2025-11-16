package ru.glockapps.whereismymoney.screens.accounts.group

import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import ru.glockapps.whereismymoney.common.snackbar.SnackbarManager
import ru.glockapps.whereismymoney.common.snackbar.SnackbarMessage.ResourceSnackbar
import ru.glockapps.whereismymoney.main.WhereIsMyMoneyViewModel
import ru.glockapps.whereismymoney.model.database.AppDatabase
import ru.glockapps.whereismymoney.model.database.entities.AccountGroup
import javax.inject.Inject
import ru.glockapps.whereismymoney.R.string as AppText

@HiltViewModel
class AccountGroupViewModel @Inject constructor(appDatabase: AppDatabase) : WhereIsMyMoneyViewModel(appDatabase) {

    private val accountGroupDao = appDatabase.accountGroupDao()
    private val groups = accountGroupDao.selectAccountGroups()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _state = MutableStateFlow(AccountGroupState())
    val state =
        combine(_state, groups) { state, groups ->
            state.copy(accountGroups = groups)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AccountGroupState())

    fun onEvent(event: AccountGroupEvent) {
        when (event) {
            AccountGroupEvent.OpenAddNewGroupDialog -> {
                _state.update { it.copy(showingAddNewGroupDialog = true) }
            }

            AccountGroupEvent.CloseAddNewGroupDialog -> {
                _state.update { it.copy(showingAddNewGroupDialog = false) }
            }

            AccountGroupEvent.CloseRemoveGroupDialog -> {
                _state.update { it.copy(showingRemoveGroupDialog = false) }
            }

            is AccountGroupEvent.OpenRemoveGroupDialog -> {
                _state.update { it.copy(showingRemoveGroupDialog = true, selectedGroup = event.accountGroup) }
            }

            AccountGroupEvent.CloseRenameGroupDialog -> {
                _state.update { it.copy(showingRenameGroupDialog = false) }
            }

            is AccountGroupEvent.OpenRenameGroupDialog -> {
                _state.update { it.copy(showingRenameGroupDialog = true, selectedGroup = event.accountGroup) }
            }

            AccountGroupEvent.CloseContextMenu -> {
                _state.update { it.copy(showingContextMenu = false) }
            }

            is AccountGroupEvent.OpenContextMenu -> {
                _state.update { it.copy(showingContextMenu = true, selectedGroup = event.accountGroup) }
            }

            is AccountGroupEvent.AddedNewGroup -> {
                val groupName = event.accountGroupName.trim()
                val currentGroups = state.value.accountGroups.map { it.name }

                if (groupName.isEmpty()) {
                    SnackbarManager.showMessage(
                        ResourceSnackbar(AppText.account_group_name_empty),
                    )
                } else if (currentGroups.contains(groupName)) {
                    SnackbarManager.showMessage(
                        ResourceSnackbar(AppText.account_group_group_already_exists),
                    )
                } else {
                    _state.update { it.copy(showingAddNewGroupDialog = false) }
                    // There is group with id = 0, so positions start from 0
                    val accountGroup = AccountGroup(0, groupName, state.value.accountGroups.size)
                    launchCatching { accountGroupDao.upsert(accountGroup) }
                }
            }

            is AccountGroupEvent.ConfirmedGroupRemoval -> {
                launchCatching {
                    accountGroupDao.delete(event.accountGroup)
                    updateAllGroupPositions()
                }
                _state.update { it.copy(showingRemoveGroupDialog = false) }
            }

            is AccountGroupEvent.RenamedGroup -> {
                val changedGroup = event.accountGroup.copy(name = event.newName)
                _state.update { it.copy(showingRenameGroupDialog = false) }
                launchCatching { accountGroupDao.update(changedGroup) }
            }
        }
    }

    private suspend fun updateAllGroupPositions() {
        val groups = accountGroupDao.selectAccountGroupsOnce()
        updatePositions(groups)
    }

    private suspend fun updatePositions(groups: List<AccountGroup>) {
        val groupsToUpdate = groups.sortedBy { it.position }
            .mapIndexed { index, account ->
                // There is group with id = 0, so positions start from 0
                account.copy(position = index)
            }

        accountGroupDao.update(groupsToUpdate)
    }
}
