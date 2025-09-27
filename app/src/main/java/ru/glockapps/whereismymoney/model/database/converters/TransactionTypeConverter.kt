package ru.glockapps.whereismymoney.model.database.converters

import androidx.room.TypeConverter
import ru.glockapps.whereismymoney.model.enums.transaction.TransactionType

@Suppress("Unused")
class TransactionTypeConverter {
    @TypeConverter
    fun fromTransactionType(value: TransactionType): String = value.name

    @TypeConverter
    fun toTransactionType(value: String): TransactionType = TransactionType.valueOf(value)
}
