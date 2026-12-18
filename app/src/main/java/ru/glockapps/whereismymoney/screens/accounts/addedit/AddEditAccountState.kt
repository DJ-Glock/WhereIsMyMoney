package ru.glockapps.whereismymoney.screens.accounts.addedit

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.fromColorLong
import ru.glockapps.whereismymoney.common.models.currency.PriceFormatter
import ru.glockapps.whereismymoney.model.enums.account.AccountType
import ru.glockapps.whereismymoney.common.models.impl.AccountGroupDropdownListItem
import ru.glockapps.whereismymoney.model.database.entities.Account
import ru.glockapps.whereismymoney.model.database.entities.AccountGroup
import ru.glockapps.whereismymoney.model.defaults.Constants.EMPTY_STRING
import java.util.Currency

data class AddEditAccountState(
    val accountsWithGroups: Map<AccountGroup, List<Account>> = emptyMap(),
    val accountGroups: List<AccountGroup> = emptyList(),
    val activeAccountGroups: List<AccountGroup> = emptyList(),
    val selectedAccount: Account? = null,
    val selectedGroup: AccountGroup? = null,
    val editingAccount: Boolean = false,
    val showingImagePicker: Boolean = false,

    val accountName: String = "",
    val accountType: AccountType = AccountType.CURRENT,
    val currency: Currency = Currency.getInstance(PriceFormatter.DEFAULT_CURRENCY_CODE),
    val currencyLocked: Boolean = false,
    val countryCode: String? = null,
    val usedCountryCodes: Set<String> = emptySet(),
    val balance: String = "0.0",
    val creditLimit: String = "0.0",
    val accountGroup: AccountGroup = AccountGroup(),
    val position: Int = 0,
    val hidden: Boolean = false,
    val colorLong: Long = 0,
    val iconName: String = EMPTY_STRING,
) {
    val accountGroupsDropdownList: List<AccountGroupDropdownListItem>
        get() = accountGroups.map { AccountGroupDropdownListItem(it) }

    val usedColors: List<Color>
        get() = accountsWithGroups.values
            .flatten()
            .filter { it.closeTime == null }
            .map { it.colorLong }
            .toSet()
            .toList()
            .map { Color.fromColorLong(it) }
}
