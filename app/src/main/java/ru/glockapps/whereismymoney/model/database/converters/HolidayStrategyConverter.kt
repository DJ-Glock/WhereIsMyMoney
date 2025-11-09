package ru.glockapps.whereismymoney.model.database.converters

import androidx.room.TypeConverter
import ru.glockapps.whereismymoney.model.enums.transaction.HolidayStrategy

class HolidayStrategyConverter {
    @TypeConverter
    fun fromHolidayStrategy(value: HolidayStrategy): String = value.name

    @TypeConverter
    fun toHolidayStrategy(value: String): HolidayStrategy = HolidayStrategy.valueOf(value)
}
