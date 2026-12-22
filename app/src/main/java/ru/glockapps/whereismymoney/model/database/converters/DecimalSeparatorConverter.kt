package ru.glockapps.whereismymoney.model.database.converters

import androidx.room.TypeConverter
import ru.glockapps.whereismymoney.model.enums.transaction.DecimalSeparator

class DecimalSeparatorConverter {
    @TypeConverter
    fun fromDecimalSeparator(value: DecimalSeparator): String = value.name

    @TypeConverter
    fun toDecimalSeparator(value: String): DecimalSeparator = DecimalSeparator.valueOf(value)
}
