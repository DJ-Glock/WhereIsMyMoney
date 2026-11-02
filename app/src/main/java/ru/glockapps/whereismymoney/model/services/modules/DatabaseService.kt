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
import java.io.File
import javax.inject.Singleton

@Suppress("Unused")
@Module
@InstallIn(SingletonComponent::class)
object DatabaseService {
    const val DATABASE_NAME = "where-is-my-money.db"

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): AppDatabase = Room
        .databaseBuilder(context, AppDatabase::class.java, DATABASE_NAME)
        .addMigrations()
        .build()
        .also {
            CoroutineScope(Dispatchers.Default).launch {
                it.accountGroupDao().insertDefaultValue()
                it.settingsDao().insertDefaultValue()
            }
        }

    /**
     * Moves all changes from the WAL journal into the main database file.
     * Backup copies only the main file, so without this the latest changes would be lost.
     */
    fun checkpoint(database: AppDatabase) {
        database.openHelper.writableDatabase
            .query("PRAGMA wal_checkpoint(TRUNCATE)")
            .use { it.moveToFirst() }
    }

    /**
     * Removes WAL journal files left from the previous database.
     * Restore replaces only the main file, and SQLite would apply the stale journal on top of it.
     */
    fun deleteJournalFiles(context: Context) {
        val databaseFile = context.getDatabasePath(DATABASE_NAME)
        listOf("-wal", "-shm", "-journal").forEach { suffix ->
            File(databaseFile.path + suffix).delete()
        }
    }
}
