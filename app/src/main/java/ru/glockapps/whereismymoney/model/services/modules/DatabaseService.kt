package ru.glockapps.whereismymoney.model.services.modules

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import ru.glockapps.whereismymoney.model.database.AccountTypeMigration
import ru.glockapps.whereismymoney.model.database.AppDatabase
import ru.glockapps.whereismymoney.model.database.DecimalMigration
import ru.glockapps.whereismymoney.model.database.ImportSettingsMigration
import ru.glockapps.whereismymoney.model.database.UniqueFxRateMigration
import java.io.File
import javax.inject.Singleton

@Suppress("Unused")
@Module
@InstallIn(SingletonComponent::class)
object DatabaseService {
    const val DATABASE_NAME = "where-is-my-money.db"

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): AppDatabase =
        databaseBuilder(context, DATABASE_NAME).build()

    internal fun databaseBuilder(context: Context, name: String) = Room
        .databaseBuilder(context, AppDatabase::class.java, name)
        .addMigrations(DecimalMigration, UniqueFxRateMigration, AccountTypeMigration, ImportSettingsMigration)
        .addCallback(DefaultRowsCallback)

    /** Default rows are created while the database opens, so that the very first query already finds them */
    object DefaultRowsCallback : RoomDatabase.Callback() {
        override fun onOpen(db: SupportSQLiteDatabase) {
            db.execSQL("INSERT OR IGNORE INTO ACCOUNT_GROUP VALUES(0,'',0, 0)")
            // Other columns get their default values from the table definition
            db.execSQL("INSERT OR IGNORE INTO SETTINGS (ID) VALUES (1)")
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
