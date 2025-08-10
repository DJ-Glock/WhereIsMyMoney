package ru.glockapps.whereismymoney.screens.accounts.child.addedit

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
import ru.glockapps.whereismymoney.model.database.entities.Account
import java.time.LocalDateTime
import javax.inject.Inject
import kotlin.math.absoluteValue
import ru.glockapps.whereismymoney.R.string as AppText

@HiltViewModel
class AddEditAccountViewModel @Inject constructor(appDatabase: AppDatabase) : WhereIsMyMoneyViewModel() {

    private val accountDao = appDatabase.accountDao()
    private val accountGroupDao = appDatabase.accountGroupDao()

    private val accountsWithGroups = accountDao.selectActiveAccountsWithGroups()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), emptyMap())
    private val groups = accountGroupDao.selectAccountGroups()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), emptyList())
    private val activeGroups = accountGroupDao.selectGroupsInUse()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), emptyList())

    private val _state = MutableStateFlow(AddEditAccountState())

    val state =
        combine(
            _state,
            accountsWithGroups,
            groups,
            activeGroups,
        ) { state, accountsWithGroups, groups, activeGroups ->
            state.copy(
                accountsWithGroups = accountsWithGroups,
                accountGroups = groups,
                activeAccountGroups = activeGroups,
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
                    val account = accountDao.selectAccountById(event.accountId)
                    val group = accountGroupDao.selectGroupById(account.groupId)

                    _state.update {
                        it.copy(
                            selectedAccount = account,
                            accountName = account.name,
                            accountType = account.type,
                            currency = account.currency,
                            balance = account.balance.toString(),
                            creditLimit = account.creditLimit.toString(),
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
                _state.update { it.copy(colorLong = event.color.value.toLong()) }
            }

            is AddEditAccountEvent.SetType -> {
                _state.update { it.copy(accountType = event.type) }
            }

            is AddEditAccountEvent.SetCurrency -> {
                _state.update { it.copy(currency = event.currency) }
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
                if (state.value.accountName.trim().isEmpty()) {
                    SnackbarManager.showMessage(
                        ResourceSnackbar(AppText.accounts_add_account_name_empty),
                    )
                } else {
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
                            name = state.value.accountName,
                            currency = state.value.currency,
                            type = state.value.accountType,
                            balance = state.value.balance.toDoubleOrNull() ?: 0.0,
                            creditLimit = state.value.creditLimit.toDoubleOrNull()?.absoluteValue ?: 0.0,
                            openTime = LocalDateTime.now(),
                            closeTime = null,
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
                            val account = Account(
                                id = selectedAccount.id,
                                name = state.value.accountName,
                                currency = state.value.currency,
                                type = state.value.accountType,
                                balance = state.value.balance.toDoubleOrNull() ?: 0.0,
                                creditLimit = state.value.creditLimit.toDoubleOrNull()?.absoluteValue ?: 0.0,
                                openTime = LocalDateTime.now(),
                                closeTime = null,
                                hidden = state.value.hidden,
                                iconName = state.value.iconName,
                                position = state.value.position,
                                groupId = state.value.accountGroup.id,
                                colorLong = state.value.colorLong,
                            )

                            launchCatching { accountDao.update(account) }
                        }
                    }
                }
            }
        }
    }

    companion object {
        val ACCOUNT_ICON_NAMES = listOf(
            "ic_acc_account_balance",
            "ic_acc_account_balance_wallet",
            "ic_acc_assured_workload",
            "ic_acc_attach_money",
            "ic_acc_card_membership",
            "ic_acc_card_travel",
            "ic_acc_credit_card",
            "ic_acc_credit_card_clock",
            "ic_acc_credit_card_heart",
            "ic_acc_currency_bitcoin",
            "ic_acc_currency_pound",
            "ic_acc_currency_ruble",
            "ic_acc_euro_symbol",
            "ic_acc_payment_card",
            "ic_acc_payments",
            "ic_acc_universal_currency_alt",
            "ic_acc_wallet"
        )
    }
}
