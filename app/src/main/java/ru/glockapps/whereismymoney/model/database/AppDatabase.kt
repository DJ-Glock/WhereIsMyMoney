package ru.glockapps.whereismymoney.model.database

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import ru.glockapps.whereismymoney.model.database.converters.AccountTypeConverter
import ru.glockapps.whereismymoney.model.database.converters.BigDecimalConverter
import ru.glockapps.whereismymoney.model.database.converters.CategoryTypeConverter
import ru.glockapps.whereismymoney.model.database.converters.CurrencyConverter
import ru.glockapps.whereismymoney.model.database.converters.HolidayStrategyConverter
import ru.glockapps.whereismymoney.model.database.converters.IntervalTypeConverter
import ru.glockapps.whereismymoney.model.database.converters.LocalDateConverter
import ru.glockapps.whereismymoney.model.database.converters.LocalDateTimeConverter
import ru.glockapps.whereismymoney.model.database.converters.MainScreenConverter
import ru.glockapps.whereismymoney.model.database.converters.ScheduledViewModeConverter
import ru.glockapps.whereismymoney.model.database.converters.TransactionTypeConverter
import ru.glockapps.whereismymoney.model.database.dao.AccountDao
import ru.glockapps.whereismymoney.model.database.dao.AccountGroupDao
import ru.glockapps.whereismymoney.model.database.dao.CategoryDao
import ru.glockapps.whereismymoney.model.database.dao.FxRateDao
import ru.glockapps.whereismymoney.model.database.dao.FxRateOverrideDao
import ru.glockapps.whereismymoney.model.database.dao.HolidayDao
import ru.glockapps.whereismymoney.model.database.dao.ScheduledTransactionDao
import ru.glockapps.whereismymoney.model.database.dao.SettingsDao
import ru.glockapps.whereismymoney.model.database.dao.TransactionDao
import ru.glockapps.whereismymoney.model.database.entities.Account
import ru.glockapps.whereismymoney.model.database.entities.AccountGroup
import ru.glockapps.whereismymoney.model.database.entities.Category
import ru.glockapps.whereismymoney.model.database.entities.FxRate
import ru.glockapps.whereismymoney.model.database.entities.FxRateOverride
import ru.glockapps.whereismymoney.model.database.entities.Holiday
import ru.glockapps.whereismymoney.model.database.entities.ScheduledTransaction
import ru.glockapps.whereismymoney.model.database.entities.Settings
import ru.glockapps.whereismymoney.model.database.entities.Transaction

@Database(
    entities = [
        Account::class,
        AccountGroup::class,
        Category::class,
        FxRate::class,
        FxRateOverride::class,
        Holiday::class,
        Settings::class,
        ScheduledTransaction::class,
        Transaction::class,
    ],
    version = 13,
    autoMigrations = [
        AutoMigration(from = 1, to = 2),
        AutoMigration(from = 2, to = 3),
        AutoMigration(from = 3, to = 4),
        AutoMigration(from = 4, to = 5),
        AutoMigration(from = 5, to = 6),
        AutoMigration(from = 6, to = 7),
        AutoMigration(from = 9, to = 10),
        AutoMigration(from = 10, to = 11),
        AutoMigration(from = 11, to = 12),
        AutoMigration(from = 12, to = 13),
    ],
)
@TypeConverters(
    AccountTypeConverter::class,
    BigDecimalConverter::class,
    CategoryTypeConverter::class,
    CurrencyConverter::class,
    IntervalTypeConverter::class,
    HolidayStrategyConverter::class,
    LocalDateTimeConverter::class,
    LocalDateConverter::class,
    MainScreenConverter::class,
    ScheduledViewModeConverter::class,
    TransactionTypeConverter::class,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun accountDao(): AccountDao
    abstract fun accountGroupDao(): AccountGroupDao

    abstract fun categoryDao(): CategoryDao

    abstract fun fxRateDao(): FxRateDao

    abstract fun fxRateOverrideDao(): FxRateOverrideDao

    abstract fun holidayDao(): HolidayDao

    abstract fun settingsDao(): SettingsDao

    abstract fun scheduledTransactionDao(): ScheduledTransactionDao

    abstract fun transactionDao(): TransactionDao
}
