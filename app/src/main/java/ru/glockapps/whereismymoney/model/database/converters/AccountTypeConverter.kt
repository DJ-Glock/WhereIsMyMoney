package ru.glockapps.whereismymoney.model.database.converters

import androidx.room.TypeConverter
import ru.glockapps.whereismymoney.model.enums.account.AccountType

class AccountTypeConverter {
    @TypeConverter
    fun fromAccountType(value: AccountType): String = value.name

    @TypeConverter
    fun toAccountType(value: String): AccountType =
        if (value == "DEBT") AccountType.CURRENT else AccountType.valueOf(value)
}
