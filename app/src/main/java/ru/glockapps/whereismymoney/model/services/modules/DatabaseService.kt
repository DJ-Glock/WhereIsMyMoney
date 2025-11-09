package ru.glockapps.whereismymoney.model.services.modules

import android.content.Context
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import ru.glockapps.whereismymoney.model.database.AppDatabase
import javax.inject.Singleton

@Suppress("Unused")
@Module
@InstallIn(SingletonComponent::class)
object DatabaseService {
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): AppDatabase = Room
        .databaseBuilder(context, AppDatabase::class.java, "where-is-my-money.db")
        .addMigrations()
        .build()
        .also {
            CoroutineScope(Dispatchers.Default).launch {
                it.accountGroupDao().insertDefaultValue()
                it.settingsDao().insertDefaultValue()
            }
        }
}
