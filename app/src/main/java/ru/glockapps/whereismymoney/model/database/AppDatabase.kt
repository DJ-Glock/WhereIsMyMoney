package ru.glockapps.whereismymoney.model.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import ru.glockapps.whereismymoney.model.database.converters.AccountTypeConverter
import ru.glockapps.whereismymoney.model.database.converters.CurrencyConverter
import ru.glockapps.whereismymoney.model.database.converters.LocalDateTimeConverter
import ru.glockapps.whereismymoney.model.database.dao.AccountDao
import ru.glockapps.whereismymoney.model.database.dao.AccountGroupDao
import ru.glockapps.whereismymoney.model.database.dao.SettingsDao
import ru.glockapps.whereismymoney.model.database.entities.Account
import ru.glockapps.whereismymoney.model.database.entities.AccountGroup
import ru.glockapps.whereismymoney.model.database.entities.Settings

@Database(entities = [Account::class, AccountGroup::class, Settings::class], version = 1)
@TypeConverters(
    AccountTypeConverter::class,
    CurrencyConverter::class,
    LocalDateTimeConverter::class,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun accountDao(): AccountDao
    abstract fun accountGroupDao(): AccountGroupDao

    abstract fun settingsDao(): SettingsDao
}
