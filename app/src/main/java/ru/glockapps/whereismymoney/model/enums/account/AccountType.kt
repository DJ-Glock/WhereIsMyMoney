package ru.glockapps.whereismymoney.model.enums.account

import ru.glockapps.whereismymoney.R.string as AppText

enum class AccountType(val resourceId: Int) {
    CURRENT(AppText.account_type_current),
    CREDIT(AppText.account_type_credit),
    DEBT(AppText.account_type_debt),
}
