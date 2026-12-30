package ru.glockapps.whereismymoney.model.database

import android.content.Context
import android.content.ContextWrapper
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import androidx.room.RoomDatabase
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import ru.glockapps.whereismymoney.common.models.currency.PriceFormatter
import ru.glockapps.whereismymoney.model.services.modules.DatabaseService
import java.io.File
import java.io.RandomAccessFile
import java.util.concurrent.CountDownLatch
import kotlin.time.Duration.Companion.seconds

@RunWith(RobolectricTestRunner::class)
class DatabaseRestoreTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val liveName = DatabaseService.DATABASE_NAME
    private val backup = context.getDatabasePath("backup.sqlite3")
    private lateinit var current: AppDatabase

    @Before
    fun setUp() {
        current = DatabaseService.provideDatabase(context)
        current.openHelper.writableDatabase.execSQL("UPDATE SETTINGS SET DEFAULT_CURRENCY_CODE = 'GBP' WHERE ID = 1")
    }

    @After
    fun tearDown() {
        PriceFormatter.setMainCurrency(PriceFormatter.DEFAULT_CURRENCY_CODE)
        current.close()
        context.deleteDatabase(liveName)
        context.deleteDatabase(backup.name)
    }

    private fun createBackup(version: Int = AppDatabase.VERSION, edit: SQLiteDatabase.() -> Unit = {}) {
        context.deleteDatabase(backup.name)
        context.openOrCreateDatabase(backup.name, Context.MODE_PRIVATE, null).use { db ->
            createSchema(db, version)
            db.execSQL("INSERT INTO SETTINGS (ID, DEFAULT_CURRENCY_CODE) VALUES (1, 'USD')")
            db.edit()
        }
    }

    private suspend fun restore() {
        var requested = false
        DatabaseRestore.restore(context, backup::inputStream) { requested = true }
        assertTrue(requested)
    }

    private fun reopen() {
        current.close()
        current = DatabaseService.provideDatabase(context)
    }

    private suspend fun assertRejected(): Throwable? {
        val error = runCatching { restore() }.exceptionOrNull()
        assertNotNull(error)
        assertTrue(current.isOpen)
        assertEquals("GBP", current.settingsDao().selectSettingsOnce().defaultCurrency.currencyCode)
        assertFalse(context.databaseList().any { it.startsWith("restore-") })
        return error
    }

    @Test
    fun `only the app database sets amount decimals`() = runBlocking {
        createBackup { execSQL("UPDATE SETTINGS SET DEFAULT_CURRENCY_CODE = 'KWD'") }
        restore()
        assertEquals(2, PriceFormatter.MAX_DECIMAL_LENGTH)

        reopen()
        assertEquals("KWD", current.settingsDao().selectSettingsOnce().defaultCurrency.currencyCode)
        assertEquals(3, PriceFormatter.MAX_DECIMAL_LENGTH)
    }

    @Test
    fun `required tables match every exported schema`() {
        for (version in 1..AppDatabase.VERSION) {
            val entities = exportedSchema(version).getJSONArray("entities")
            val tables = (0 until entities.length()).map { entities.getJSONObject(it).getString("tableName") }
            assertEquals("version $version", tables.toSet() + "room_master_table", DatabaseRestore.tablesFor(version))
        }
    }

    @Test
    fun `restores a current copy and leaves the source intact`() = runBlocking {
        val sourceName = "source.db"
        val room = DatabaseService.databaseBuilder(context, sourceName)
            .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
            .build()
        try {
            room.openHelper.writableDatabase.execSQL("UPDATE SETTINGS SET DEFAULT_CURRENCY_CODE = 'USD' WHERE ID = 1")
            assertTrue(DatabaseService.checkpoint(room))
            context.getDatabasePath(sourceName).copyTo(backup)
        } finally {
            room.close()
            context.deleteDatabase(sourceName)
        }
        val source = backup.readBytes()
        restore()
        assertTrue(current.isOpen)
        assertEquals("GBP", current.settingsDao().selectSettingsOnce().defaultCurrency.currencyCode)
        assertTrue(source.contentEquals(backup.readBytes()))
        assertFalse(context.databaseList().any { it.startsWith("restore-") })

        reopen()
        current.openHelper.readableDatabase.query("SELECT DEFAULT_CURRENCY_CODE FROM SETTINGS WHERE ID = 1").use {
            assertTrue(it.moveToFirst())
            assertEquals("USD", it.getString(0))
        }
        current.openHelper.writableDatabase.execSQL("UPDATE SETTINGS SET DEFAULT_CURRENCY_CODE = 'CAD' WHERE ID = 1")
        reopen()
        assertEquals("CAD", current.settingsDao().selectSettingsOnce().defaultCurrency.currencyCode)
    }

    @Test
    fun `backup after reopening the database includes recent writes and restores independently`() = runBlocking {
        // A new process handles the picker result without any prior backup initialization.
        reopen()
        DatabaseBackup.save(context, current, Uri.fromFile(backup))
        assertTrue(backup.length() > 0)

        current.openHelper.writableDatabase.execSQL("UPDATE SETTINGS SET DEFAULT_CURRENCY_CODE = 'USD' WHERE ID = 1")
        assertEquals("USD", current.settingsDao().selectSettingsOnce().defaultCurrency.currencyCode)
        restore()
        reopen()
        assertEquals("GBP", current.settingsDao().selectSettingsOnce().defaultCurrency.currencyCode)
    }

    @Test
    fun `backup keeps Room writable and includes committed WAL changes`() = runBlocking {
        val db = current.openHelper.writableDatabase
        db.execSQL("UPDATE SETTINGS SET DEFAULT_CURRENCY_CODE = 'EUR' WHERE ID = 1")
        DatabaseBackup.save(context, current, Uri.fromFile(backup))
        db.execSQL("UPDATE SETTINGS SET DEFAULT_CURRENCY_CODE = 'CAD' WHERE ID = 1")
        assertEquals("CAD", current.settingsDao().selectSettingsOnce().defaultCurrency.currencyCode)
        restore()
        reopen()
        assertEquals("EUR", current.settingsDao().selectSettingsOnce().defaultCurrency.currencyCode)
    }

    @Test
    fun `failed export removes its snapshot and permits retry`() = runBlocking {
        val failure = runCatching { DatabaseBackup.save(context, current, Uri.fromFile(context.filesDir)) }
        assertTrue(failure.isFailure)
        assertTrue(current.isOpen)
        assertFalse(context.cacheDir.listFiles().orEmpty().any { it.name.startsWith("backup-") })
        DatabaseBackup.save(context, current, Uri.fromFile(backup))
        assertTrue(backup.length() > 0)
    }

    @Test
    fun `concurrent readers and writers all open the restored database`() = runBlocking {
        createBackup()
        restore()
        reopen()
        val start = CompletableDeferred<Unit>()
        val results = List(4) { index ->
            async(Dispatchers.IO) {
                start.await()
                val helper = current.openHelper
                val db = if (index % 2 == 0) helper.readableDatabase else helper.writableDatabase
                db.query("SELECT DEFAULT_CURRENCY_CODE FROM SETTINGS WHERE ID = 1").use {
                    assertTrue(it.moveToFirst())
                    it.getString(0)
                }
            }
        }
        start.complete(Unit)
        assertEquals(List(4) { "USD" }, results.awaitAll())
    }

    @Test
    fun `migrates a v22 copy before installation`() = runBlocking {
        createBackup(22) { execSQL("INSERT INTO NOTIFICATION_IMPORT (ID, ENABLED, SMS_ENABLED) VALUES (1, 0, 1)") }
        restore()
        reopen()
        assertEquals(AppDatabase.VERSION, current.openHelper.writableDatabase.version)
        assertTrue(current.settingsDao().selectSettingsOnce().importSms)
    }

    @Test
    fun `old backups without a settings row use migration defaults and keep accounts`() = runBlocking {
        for (version in listOf(7, 13)) {
            createBackup(version) {
                execSQL("DELETE FROM SETTINGS")
                execSQL("INSERT INTO ACCOUNT_GROUP VALUES (0,'',0,0)")
                execSQL(
                    """INSERT INTO ACCOUNT (NAME, CURRENCY, TYPE, INITIAL_BALANCE, BALANCE, CREDIT_LIMIT,
                       OPEN_TIME, IS_HIDDEN, GROUP_ID, POSITION, ICON_NAME, COLOR)
                       VALUES ('Savings', 'GBP', 'CURRENT', '0', '35.75', '0', 0, 0, 0, 0, '', 0)""",
                )
            }
            restore()
            reopen()
            assertEquals("EUR", current.settingsDao().selectSettingsOnce().defaultCurrency.currencyCode)
            current.openHelper.readableDatabase.query("SELECT BALANCE FROM ACCOUNT WHERE NAME = 'Savings'").use {
                assertTrue(it.moveToFirst())
                assertEquals("35.75", it.getString(0))
            }
        }
    }

    @Test
    fun `cancelling a slow input keeps the live database and does not request a restart`() = runBlocking {
        createBackup()
        val reading = CompletableDeferred<Unit>()
        val resume = CountDownLatch(1)
        var restarted = false
        val request = launch {
            DatabaseRestore.restore(
                context,
                openInput = {
                    reading.complete(Unit)
                    resume.await()
                    backup.inputStream()
                },
                restart = { restarted = true },
            )
        }
        try {
            withTimeout(5.seconds) {
                reading.await()
                request.cancelAndJoin()
            }
        } finally {
            resume.countDown()
        }
        assertFalse(restarted)
        assertTrue(current.isOpen)
        assertFalse(context.databaseList().any { it.startsWith("restore-") })
        reopen()
        assertEquals("GBP", current.settingsDao().selectSettingsOnce().defaultCurrency.currencyCode)
    }

    @Test
    fun `failed restart cannot trigger a restore on a later launch`() = runBlocking {
        createBackup()
        val error = runCatching {
            DatabaseRestore.restore(context, backup::inputStream) { error("Restart failed") }
        }.exceptionOrNull()
        assertEquals("Restart failed", error?.message)
        reopen()
        assertEquals("GBP", current.settingsDao().selectSettingsOnce().defaultCurrency.currencyCode)
    }

    @Test
    fun `failed atomic move discards the pending restore and preserves the database`() = runBlocking {
        createBackup()
        restore()
        current.close()
        val blocked = object : ContextWrapper(context) {
            // Moving a file onto an existing directory must fail.
            override fun getDatabasePath(name: String): File = noBackupFilesDir
        }
        assertFalse(DatabaseRestore.installPending(blocked))
        current = DatabaseService.provideDatabase(context)
        assertEquals("GBP", current.settingsDao().selectSettingsOnce().defaultCurrency.currencyCode)
    }

    @Test
    fun `an active WAL writer prevents a successful checkpoint`() {
        val flags = SQLiteDatabase.OPEN_READWRITE or SQLiteDatabase.ENABLE_WRITE_AHEAD_LOGGING
        SQLiteDatabase.openDatabase(context.getDatabasePath(liveName).path, null, flags).use { writer ->
            writer.beginTransactionNonExclusive()
            try {
                assertFalse(DatabaseService.checkpoint(current))
            } finally {
                writer.endTransaction()
            }
        }
        assertTrue(DatabaseService.checkpoint(current))
    }

    @Test
    fun `rejects renamed files and truncated databases`() = runBlocking {
        backup.writeText("this is not a SQLite database")
        assertRejected()
        createBackup()
        backup.writeBytes(backup.readBytes().dropLast(4096).toByteArray())
        assertRejected()
        Unit
    }

    @Test
    fun `rejects corruption inside a table without a change in file length`() = runBlocking {
        var offset = 0L
        createBackup {
            rawQuery("SELECT rootpage FROM sqlite_master WHERE name = 'FX_RATE'", null).use {
                assertTrue(it.moveToFirst())
                offset = (it.getLong(0) - 1) * pageSize
            }
        }
        RandomAccessFile(backup, "rw").use {
            it.seek(offset)
            it.write(0) // Invalid B-tree page type
        }
        assertRejected()
        Unit
    }

    @Test
    fun `rejects a foreign database with the same version and an incompatible migration`() = runBlocking {
        context.openOrCreateDatabase(backup.name, Context.MODE_PRIVATE, null).use {
            it.execSQL("CREATE TABLE OTHER (id INTEGER PRIMARY KEY)")
            it.version = AppDatabase.VERSION
        }
        assertRejected()
        createBackup(22) {
            execSQL("DROP TABLE NOTIFICATION_IMPORT")
            execSQL("CREATE TABLE NOTIFICATION_IMPORT (ID INTEGER PRIMARY KEY)")
        }
        assertRejected()
        Unit
    }

    @Test
    fun `rejects unset and future user versions`() = runBlocking {
        for (value in listOf(0, AppDatabase.VERSION + 1)) {
            createBackup { version = value }
            assertTrue(assertRejected() is DatabaseRestore.UnsupportedVersion)
        }
    }

    @Test
    fun `rejects missing tables and modified columns even with a valid Room hash`() = runBlocking {
        createBackup { execSQL("DELETE FROM SETTINGS") }
        assertRejected()
        createBackup { execSQL("DROP TABLE FX_RATE") }
        assertRejected()
        createBackup { execSQL("ALTER TABLE SETTINGS ADD COLUMN UNKNOWN INTEGER") }
        assertRejected()
        createBackup { execSQL("UPDATE room_master_table SET identity_hash = 'wrong'") }
        assertRejected()
        Unit
    }

    @Test
    fun `rejects broken foreign keys`() = runBlocking {
        createBackup {
            execSQL("PRAGMA foreign_keys = OFF")
            execSQL(
                """INSERT INTO ACCOUNT (NAME, CURRENCY, TYPE, INITIAL_BALANCE, BALANCE, CREDIT_LIMIT,
                    OPEN_TIME, IS_HIDDEN, GROUP_ID, POSITION, ICON_NAME, COLOR)
                    VALUES ('Test', 'EUR', 'CASH', '0', '0', '0', 0, 0, 999, 0, '', 0)""",
            )
        }
        assertRejected()
        Unit
    }
}
