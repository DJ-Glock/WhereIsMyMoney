package ru.glockapps.whereismymoney.screens.accounts.view

import ru.glockapps.whereismymoney.common.models.currency.PriceFormatter
import ru.glockapps.whereismymoney.model.database.entities.Account
import ru.glockapps.whereismymoney.model.database.entities.AccountGroup
import ru.glockapps.whereismymoney.model.database.entities.FxRate
import ru.glockapps.whereismymoney.model.database.entities.Settings
import ru.glockapps.whereismymoney.model.database.entities.sumUpBalance
import java.math.BigDecimal

data class AccountsState(
    val accounts: Map<AccountGroup, List<Account>> = emptyMap(),
    val accountGroups: List<AccountGroup> = emptyList(),
    val selectedAccount: Account? = null,
    val archivedAccounts: List<Account> = emptyList(),
    val fxRates: List<FxRate> = emptyList(),

    val showingScreenContextMenu: Boolean = false,
    val showingContextMenu: Boolean = false,
    val showingArchived: Boolean = false,
    val archivingAccount: Boolean = false,
    val unarchivingAccount: Boolean = false,
    val removingAccount: Boolean = false,
    val reorderingMode: Boolean = false,
    val swipedAccount: Account? = null,

    val settings: Settings = Settings(1, false, PriceFormatter.DEFAULT_CURRENCY),
) {
    val archivedAccountsExist
        get() = archivedAccounts.isNotEmpty()

    val totalBalance: BigDecimal = accounts.values.flatten().sumUpBalance(settings.defaultCurrency, fxRates)
}
