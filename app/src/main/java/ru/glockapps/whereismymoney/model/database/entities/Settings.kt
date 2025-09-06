package ru.glockapps.whereismymoney.model.database.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import ru.glockapps.cafemanager.common.models.currency.PriceCurrency
import ru.glockapps.whereismymoney.model.enums.category.CategoryType
import java.util.Currency

@Entity("SETTINGS")
data class Settings(
    @PrimaryKey @ColumnInfo("ID") val id: Int = 1,
    @ColumnInfo("SHOW_ARCHIVED_ACCOUNTS", defaultValue = "0")
    val showArchived: Boolean = false,
    @ColumnInfo("DEFAULT_CURRENCY_CODE", defaultValue = "EUR")
    val defaultCurrency: Currency = PriceCurrency.DEFAULT_CURRENCY,
)
