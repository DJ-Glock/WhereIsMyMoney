package ru.glockapps.whereismymoney.screens.accounts.view

import ru.glockapps.cafemanager.common.models.currency.PriceCurrency
import ru.glockapps.whereismymoney.model.database.entities.Account
import ru.glockapps.whereismymoney.model.database.entities.AccountGroup
import ru.glockapps.whereismymoney.model.database.entities.Settings

data class AccountsState(
    val accounts: Map<AccountGroup, List<Account>> = emptyMap(),
    val accountGroups: List<AccountGroup> = emptyList(),
    val selectedAccount: Account? = null,
    val archivedAccounts: List<Account> = emptyList(),

    val showingScreenContextMenu: Boolean = false,
    val showingContextMenu: Boolean = false,
    val showingArchived: Boolean = false,
    val archivingAccount: Boolean = false,
    val unarchivingAccount: Boolean = false,
    val removingAccount: Boolean = false,
    val reorderingMode: Boolean = false,
    val swipedAccount: Account? = null,

    val settings: Settings = Settings(1, false, PriceCurrency.DEFAULT_CURRENCY),
) {
    val archivedAccountsExist
        get() = archivedAccounts.isNotEmpty()
}
