package ru.glockapps.whereismymoney.model.services.modules

import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import ru.glockapps.whereismymoney.common.models.currency.PriceFormatter
import ru.glockapps.whereismymoney.common.snackbar.SnackbarManager
import ru.glockapps.whereismymoney.model.database.AccountTypeMigration
import ru.glockapps.whereismymoney.model.database.AppDatabase
import ru.glockapps.whereismymoney.model.database.DatabaseRestore
import ru.glockapps.whereismymoney.model.database.DecimalMigration
import ru.glockapps.whereismymoney.model.database.ImportSettingsMigration
import ru.glockapps.whereismymoney.model.database.UniqueFxRateMigration
import java.io.File
import javax.inject.Singleton
import ru.glockapps.whereismymoney.R.string as AppText

@Suppress("Unused")
@Module
@InstallIn(SingletonComponent::class)
object DatabaseService {
    const val DATABASE_NAME = "where-is-my-money.db"

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): AppDatabase = databaseBuilder(context, DATABASE_NAME)
        .openHelperFactory { configuration ->
            RestoreOpenHelper(context, FrameworkSQLiteOpenHelperFactory().create(configuration))
        }
        .addCallback(MainCurrencyCallback)
        .build()

    // Only the singleton uses this hook. The database used for validating a backup must never install it.
    private class RestoreOpenHelper(context: Context, delegate: SupportSQLiteOpenHelper) : SupportSQLiteOpenHelper by delegate {
        // Both readers and writers wait for the same first open, including SMS and notification imports.
        private val ready by lazy {
            if (!DatabaseRestore.installPending(context)) {
                SnackbarManager.showMessage(AppText.settings_restore_failed)
            }
            delegate
        }

        override val readableDatabase: SupportSQLiteDatabase get() = ready.readableDatabase
        override val writableDatabase: SupportSQLiteDatabase get() = ready.writableDatabase
    }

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
     * Sets the decimals of amounts before the first query returns.
     * Only the singleton uses it: validating a backup must not apply the currency of that backup.
     */
    private object MainCurrencyCallback : RoomDatabase.Callback() {
        override fun onOpen(db: SupportSQLiteDatabase) {
            db.query("SELECT DEFAULT_CURRENCY_CODE FROM SETTINGS WHERE ID = 1").use {
                if (it.moveToFirst()) PriceFormatter.setMainCurrency(it.getString(0))
            }
        }
    }

    private const val CHECKPOINT_SQL = "PRAGMA wal_checkpoint(TRUNCATE)"

    private fun checkpointCompleted(cursor: Cursor): Boolean = cursor.moveToFirst() && (cursor.getInt(0) == 0)

    fun checkpoint(database: AppDatabase): Boolean = database.openHelper.writableDatabase.query(CHECKPOINT_SQL).use(::checkpointCompleted)

    /** Recover any writes left by the previous process before removing its journals. */
    internal fun prepareForReplacement(databaseFile: File) {
        if (databaseFile.isFile) {
            val flags = SQLiteDatabase.OPEN_READWRITE or SQLiteDatabase.NO_LOCALIZED_COLLATORS
            // The default corruption handler could delete the original on an open failure.
            val original = SQLiteDatabase.openDatabase(databaseFile.path, null, flags) { }
            original.use { db ->
                check(db.rawQuery(CHECKPOINT_SQL, null).use(::checkpointCompleted))
            }
        }
        listOf("-wal", "-shm", "-journal").forEach { suffix ->
            val journal = File(databaseFile.path + suffix)
            check(!journal.exists() || journal.delete())
        }
    }
}
