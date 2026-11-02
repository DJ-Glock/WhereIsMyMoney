package ru.glockapps.whereismymoney.screens.accounts.view

import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import ru.glockapps.whereismymoney.common.ext.restartApplication
import ru.glockapps.whereismymoney.common.snackbar.SnackbarManager
import ru.glockapps.whereismymoney.common.snackbar.SnackbarMessage
import ru.glockapps.whereismymoney.main.WhereIsMyMoneyViewModel
import ru.glockapps.whereismymoney.model.database.AppDatabase
import ru.glockapps.whereismymoney.model.database.entities.Account
import ru.glockapps.whereismymoney.model.database.entities.AccountGroup
import ru.glockapps.whereismymoney.model.database.entities.Settings
import ru.glockapps.whereismymoney.model.services.modules.DatabaseService
import java.time.LocalDateTime
import javax.inject.Inject

@HiltViewModel
class AccountsViewModel @Inject constructor(private val appDatabase: AppDatabase) :
    WhereIsMyMoneyViewModel(appDatabase) {

    private val accountDao = appDatabase.accountDao()
    private val accountGroupDao = appDatabase.accountGroupDao()
    private val fxRateDao = appDatabase.fxRateDao()
    private val settingsDao = appDatabase.settingsDao()

    private val accountsWithGroups = accountDao.selectActiveAccountsWithGroups()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())
    private val groups = accountGroupDao.selectAccountGroups()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    private val archivedAccounts = accountDao.selectArchivedAccounts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    private val fxRates = fxRateDao.getLatestFxRates()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    private val settings = settingsDao.selectSettings()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), Settings())

    private val _state = MutableStateFlow(AccountsState())
    private val stateOne =
        combine(
            _state,
            accountsWithGroups,
            groups,
            archivedAccounts,
            fxRates
        ) { state, accountsWithGroups, groups, archivedAccounts, fxRates ->
            state.copy(
                accounts = accountsWithGroups,
                accountGroups = groups,
                archivedAccounts = archivedAccounts,
                fxRates = fxRates
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AccountsState())

    val state = combine(stateOne, settings) { state, settings ->
        state.copy(settings = settings, showingArchived = settings.showArchived)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AccountsState())

    fun onEvent(event: AccountEvent) {
        when (event) {
            is AccountEvent.OpenContextMenu -> {
                _state.update {
                    it.copy(
                        showingContextMenu = true,
                        selectedAccount = event.accountAndGroup.first,
                    )
                }
            }

            is AccountEvent.CloseContextMenu -> {
                _state.update { it.copy(showingContextMenu = false) }
            }

            is AccountEvent.EnableReorderingMode -> {
                _state.update { it.copy(reorderingMode = true) }
            }

            is AccountEvent.DisableReorderingMode -> {
                _state.update { it.copy(reorderingMode = false) }
            }

            is AccountEvent.OpenArchiveAccountConfirmation -> {
                _state.update { it.copy(archivingAccount = true, selectedAccount = event.account) }
            }

            is AccountEvent.CloseArchiveAccountConfirmation -> {
                _state.update { it.copy(archivingAccount = false) }
            }

            is AccountEvent.OpenUnarchiveAccountConfirmation -> {
                _state.update { it.copy(unarchivingAccount = true, selectedAccount = event.account) }
            }

            is AccountEvent.CloseUnarchiveAccountConfirmation -> {
                _state.update { it.copy(unarchivingAccount = false) }
            }

            is AccountEvent.ReceivedUnarchiveAccountConfirmation -> {
                _state.update { it.copy(unarchivingAccount = false) }

                val group = state.value.accountGroups.firstOrNull { it.id == event.account.groupId } ?: AccountGroup()
                val position = (state.value.accounts[group]?.size ?: 0) + 1
                val account = event.account.copy(closeTime = null, position = position)

                launchCatching { accountDao.update(account) }
            }

            is AccountEvent.ReceivedArchiveAccountConfirmation -> {
                _state.update { it.copy(archivingAccount = false) }
                val account = event.account.copy(closeTime = LocalDateTime.now())

                launchCatching {
                    accountDao.update(account)
                    updateAccountPositions(event.account.groupId)
                }
            }

            is AccountEvent.OpenRemoveAccountConfirmation -> {
                _state.update { it.copy(removingAccount = true, selectedAccount = event.account) }
            }

            is AccountEvent.CloseRemoveAccountConfirmation -> {
                _state.update { it.copy(removingAccount = false) }
            }

            is AccountEvent.ReceivedRemoveAccountConfirmation -> {
                _state.update { it.copy(removingAccount = false) }
                launchCatching {
                    accountDao.delete(event.account)
                    updateAccountPositions(event.account.groupId)
                }
            }

            is AccountEvent.ExpandMinimizeGroup -> {
                val newState = event.accountGroup.minimized.not()
                val accountGroup = event.accountGroup.copy(minimized = newState)
                launchCatching { accountGroupDao.update(accountGroup) }
            }

            is AccountEvent.CloseScreenContextMenu -> {
                _state.update { it.copy(showingScreenContextMenu = false) }
            }

            is AccountEvent.OpenScreenContextMenu -> {
                _state.update { it.copy(showingScreenContextMenu = true) }
            }

            is AccountEvent.HideShowArchived -> {
                val showingArchived = state.value.showingArchived.not()
                _state.update { it.copy(showingArchived = showingArchived) }

                val settings = state.value.settings.copy(showArchived = showingArchived)
                launchCatching { settingsDao.update(settings) }
            }

            is AccountEvent.SwipeReveal -> {
                _state.update { it.copy(swipedAccount = event.account) }
            }

            is AccountEvent.SwipeClose -> {
                _state.update { it.copy(swipedAccount = null) }
            }

            is AccountEvent.MoveAccount -> {
                val accountDown = event.accountDown.copy(position = event.accountDown.position + 1)
                val accountUp = event.accountUp.copy(position = event.accountUp.position - 1)

                launchCatching {
                    accountDao.update(accountDown)
                    accountDao.update(accountUp)
                }
            }

            is AccountEvent.MoveAccountGroup -> {
                val groupDown = event.groupDown.copy(position = event.groupDown.position + 1)
                val groupUp = event.groupUp.copy(position = event.groupUp.position - 1)

                launchCatching {
                    accountGroupDao.update(groupDown)
                    accountGroupDao.update(groupUp)
                }
            }

            is AccountEvent.BackupDatabase -> {
                val roomBackup = event.roomBackup
                val appContext = event.appContext

                // Library copies only the main database file, so pending WAL changes must be written into it first
                DatabaseService.checkpoint(appDatabase)

                roomBackup.onCompleteListener { success, message, exitCode ->
                    if (success) {
                        appContext.restartApplication()
                    } else {
                        SnackbarManager.showMessage(
                            SnackbarMessage.StringSnackbar("Unable to backup db. Code: $exitCode Error: $message")
                        )
                    }
                }.backup()
            }

            is AccountEvent.RestoreDatabase -> {
                val roomBackup = event.roomBackup
                val appContext = event.appContext

                roomBackup.onCompleteListener { success, message, exitCode ->
                    if (success) {
                        // Journal of the replaced database would otherwise be applied on top of the restored file
                        DatabaseService.deleteJournalFiles(appContext)
                        appContext.restartApplication()
                    } else {
                        SnackbarManager.showMessage(
                            SnackbarMessage.StringSnackbar("Unable to restore db. Code: $exitCode Error: $message")
                        )
                    }
                }.restore()
            }
        }
    }

    private suspend fun updateAccountPositions(groupId: Int) {
        val accounts = accountDao.selectActiveAccountsByGroupIdOnce(groupId)
        updatePositions(accounts)
    }

    private suspend fun updatePositions(accounts: List<Account>) {
        val accountsToUpdate = accounts.sortedBy { it.position }
            .mapIndexed { index, account -> account.copy(position = index + 1) }

        accountDao.update(accountsToUpdate)
    }
}
