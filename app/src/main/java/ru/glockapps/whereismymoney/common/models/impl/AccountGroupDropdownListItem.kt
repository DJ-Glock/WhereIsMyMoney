package ru.glockapps.whereismymoney.common.models.impl

import ru.glockapps.whereismymoney.common.models.DropdownListItem
import ru.glockapps.whereismymoney.common.models.account.AccountType
import ru.glockapps.whereismymoney.model.database.entities.AccountGroup
import java.util.Currency

class AccountGroupDropdownListItem(accountGroup: AccountGroup) : DropdownListItem(accountGroup.name, accountGroup)
