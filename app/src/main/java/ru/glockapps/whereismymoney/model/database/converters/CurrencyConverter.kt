package ru.glockapps.whereismymoney.model.database.converters

import androidx.room.TypeConverter
import java.util.Currency

class CurrencyConverter {
    @TypeConverter
    fun fromCurrency(value: Currency): String = value.currencyCode

    @TypeConverter
    fun toCurrency(value: String): Currency = Currency.getInstance(value)
}
