package ru.glockapps.whereismymoney.screens.accounts.addedit

import androidx.compose.ui.graphics.toColorLong
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import ru.glockapps.whereismymoney.common.ext.toAmount
import ru.glockapps.whereismymoney.common.ext.toLocalizedPlainString
import ru.glockapps.whereismymoney.common.snackbar.SnackbarManager
import ru.glockapps.whereismymoney.common.snackbar.SnackbarMessage.ResourceSnackbar
import ru.glockapps.whereismymoney.main.WhereIsMyMoneyViewModel
import ru.glockapps.whereismymoney.model.database.AppDatabase
import ru.glockapps.whereismymoney.model.database.entities.Account
import java.time.LocalDateTime
import javax.inject.Inject
import ru.glockapps.whereismymoney.R.string as AppText

@HiltViewModel
class AddEditAccountViewModel @Inject constructor(appDatabase: AppDatabase) : WhereIsMyMoneyViewModel(appDatabase) {

    private val accountDao = appDatabase.accountDao()
    private val accountGroupDao = appDatabase.accountGroupDao()

    private val accountsWithGroups = accountDao.selectActiveAccountsWithGroups()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())
    private val groups = accountGroupDao.selectAccountGroups()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    private val activeGroups = accountGroupDao.selectGroupsInUse()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _state = MutableStateFlow(AddEditAccountState())

    /** Screen closes after a successful save, repeated taps (double tap on a slow device) must not save again */
    private var saved = false

    val state =
        combine(
            _state,
            accountsWithGroups,
            groups,
            activeGroups,
            accountDao.selectUsedCountryCodes(),
        ) { state, accountsWithGroups, groups, activeGroups, usedCountryCodes ->
            state.copy(
                accountsWithGroups = accountsWithGroups,
                accountGroups = groups,
                activeAccountGroups = activeGroups,
                usedCountryCodes = usedCountryCodes.toSet(),
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AddEditAccountState())

    fun onEvent(event: AddEditAccountEvent) {
        when (event) {
            is AddEditAccountEvent.SetAddingAccount -> {
                _state.update { it.copy(editingAccount = false) }
            }

            is AddEditAccountEvent.SetIcon -> {
                _state.update { it.copy(iconName = event.name) }
            }

            is AddEditAccountEvent.SetEditingAccount -> {
                launchCatching {
                    val account = accountDao.selectAccountByIdOnce(event.accountId)
                    val group = accountGroupDao.selectGroupByIdOnce(account.groupId)
                    val currencyLocked = accountDao.hasOperations(account.id)

                    _state.update {
                        it.copy(
                            selectedAccount = account,
                            accountName = account.name,
                            accountType = account.type,
                            currency = account.currency,
                            currencyLocked = currencyLocked,
                            countryCode = account.countryCode,
                            balance = account.balance.toLocalizedPlainString(),
                            creditLimit = account.creditLimit.toLocalizedPlainString(),
                            hidden = account.hidden,
                            accountGroup = group,
                            position = account.position,
                            colorLong = account.colorLong,
                            editingAccount = true,
                            iconName = account.iconName
                        )
                    }
                }
            }

            is AddEditAccountEvent.SetName -> {
                _state.update { it.copy(accountName = event.name) }
            }

            AddEditAccountEvent.OpenCloseImagePicker -> {
                val current = _state.value.showingImagePicker
                _state.update { it.copy(showingImagePicker = current.not()) }
            }

            is AddEditAccountEvent.SetColor -> {
                _state.update { it.copy(colorLong = event.color.toColorLong()) }
            }

            is AddEditAccountEvent.SetType -> {
                _state.update { it.copy(accountType = event.type) }
            }

            is AddEditAccountEvent.SetCurrency -> {
                _state.update { if (it.currencyLocked) it else it.copy(currency = event.currency) }
            }

            is AddEditAccountEvent.SetCountry -> {
                _state.update { it.copy(countryCode = event.countryCode) }
            }

            is AddEditAccountEvent.SetBalance -> {
                _state.update { it.copy(balance = event.balance) }
            }

            is AddEditAccountEvent.SetCreditLimit -> {
                _state.update { it.copy(creditLimit = event.creditLimit) }
            }

            is AddEditAccountEvent.SetHidden -> {
                _state.update { it.copy(hidden = event.hidden) }
            }

            is AddEditAccountEvent.SetGroup -> {
                _state.update { it.copy(accountGroup = event.accountGroup) }
            }

            is AddEditAccountEvent.SaveAccount -> {
                if (saved) return
                val navigateUp = event.navigateUp

                if (state.value.accountName.trim().isEmpty()) {
                    SnackbarManager.showMessage(
                        ResourceSnackbar(AppText.accounts_add_account_name_empty),
                    )
                } else {
                    saved = true
                    val activeGroups = state.value.activeAccountGroups
                    val group = state.value.accountGroup

                    if (!activeGroups.contains(group)) {
                        val position = activeGroups.size + 1
                        val accountGroup = group.copy(position = position)

                        launchCatching { accountGroupDao.update(accountGroup) }
                    }

                    if (state.value.selectedAccount == null) {
                        // New account
                        val accountPosition = (accountsWithGroups.value[group]?.size ?: 0) + 1
                        val account = Account(
                            id = 0,
                            name = state.value.accountName.trim(),
                            currency = state.value.currency,
                            countryCode = state.value.countryCode,
                            type = state.value.accountType,
                            initialBalance = state.value.balance.toAmount(),
                            creditLimit = state.value.creditLimit.toAmount().abs(),
                            openTime = LocalDateTime.now(),
                            hidden = state.value.hidden,
                            iconName = state.value.iconName,
                            position = accountPosition,
                            groupId = state.value.accountGroup.id,
                            colorLong = state.value.colorLong,
                        )

                        launchCatching { accountDao.insert(account) }
                    } else {
                        state.value.selectedAccount?.let { selectedAccount ->
                            // Editing account
                            val account = selectedAccount.copy(
                                name = state.value.accountName.trim(),
                                currency = state.value.currency,
                                countryCode = state.value.countryCode,
                                type = state.value.accountType,
                                creditLimit = state.value.creditLimit.toAmount().abs(),
                                hidden = state.value.hidden,
                                iconName = state.value.iconName,
                                groupId = state.value.accountGroup.id,
                                colorLong = state.value.colorLong,
                            )

                            launchCatching { accountDao.update(account) }
                        }
                    }

                    navigateUp()
                }
            }
        }
    }
}
