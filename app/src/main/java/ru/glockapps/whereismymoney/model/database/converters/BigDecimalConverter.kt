package ru.glockapps.whereismymoney.model.database.converters

import androidx.room.TypeConverter
import java.math.BigDecimal

/** TEXT affinity prevents SQLite from coercing exact decimal values to REAL. */
class BigDecimalConverter {
    @TypeConverter
    fun fromDecimal(value: BigDecimal?): String? = value?.toPlainString()

    @TypeConverter
    fun toDecimal(value: String?): BigDecimal? = value?.toBigDecimal()
}
