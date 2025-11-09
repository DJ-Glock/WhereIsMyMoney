package ru.glockapps.whereismymoney.model.database.converters

import androidx.room.TypeConverter
import ru.glockapps.whereismymoney.model.enums.transaction.IntervalType

class IntervalTypeConverter {
    @TypeConverter
    fun fromIntervalType(value: IntervalType): String = value.name

    @TypeConverter
    fun toIntervalType(value: String): IntervalType = IntervalType.valueOf(value)
}
