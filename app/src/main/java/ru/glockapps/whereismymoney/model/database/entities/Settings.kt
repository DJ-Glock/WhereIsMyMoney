package ru.glockapps.whereismymoney.model.database.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import ru.glockapps.whereismymoney.common.models.currency.PriceFormatter
import ru.glockapps.whereismymoney.model.enums.settings.MainScreen
import ru.glockapps.whereismymoney.model.enums.settings.ScheduledViewMode
import java.util.Currency

@Entity("SETTINGS")
data class Settings(
    @PrimaryKey @ColumnInfo("ID") val id: Int = 1,
    @ColumnInfo("SHOW_ARCHIVED_ACCOUNTS", defaultValue = "0")
    val showArchived: Boolean = false,
    @ColumnInfo("DEFAULT_CURRENCY_CODE", defaultValue = "EUR")
    val defaultCurrency: Currency = PriceFormatter.DEFAULT_CURRENCY,
    @ColumnInfo("MAIN_SCREEN", defaultValue = "ACCOUNTS")
    val mainScreen: MainScreen = MainScreen.ACCOUNTS,
    @ColumnInfo("SCHEDULED_VIEW_MODE", defaultValue = "LIST")
    val scheduledViewMode: ScheduledViewMode = ScheduledViewMode.LIST,
    @ColumnInfo("HIDE_PAST_HOLIDAYS", defaultValue = "1")
    val hidePastHolidays: Boolean = true,
    @ColumnInfo("LOAD_FX_RATES", defaultValue = "1")
    val loadFxRates: Boolean = true,
    @ColumnInfo("IMPORT_NOTIFICATIONS", defaultValue = "0")
    val importNotifications: Boolean = false,
    @ColumnInfo("IMPORT_SMS", defaultValue = "0")
    val importSms: Boolean = false,
)
