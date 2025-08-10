package ru.glockapps.whereismymoney.model.database.converters

import androidx.room.TypeConverter
import ru.glockapps.cafemanager.common.models.currency.PriceCurrency
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Currency

class CurrencyConverter {
    @TypeConverter
    fun fromCurrency(value: Currency): String = value.currencyCode

    @TypeConverter
    fun toCurrency(value: String): Currency = Currency.getInstance(value)
}
