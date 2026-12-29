package ru.glockapps.whereismymoney.model.database

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.RoomDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import ru.glockapps.whereismymoney.model.services.modules.DatabaseService
import java.io.DataInputStream
import java.io.File
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** Validate a private copy, then install it on the next process start. */
internal object DatabaseRestore {
    private val sqliteHeader = "SQLite format 3\u0000".toByteArray()

    class UnsupportedVersion : IllegalArgumentException()

    private fun pendingFile(context: Context) = File(context.noBackupFilesDir, "restore-pending.db")

    suspend fun restore(context: Context, openInput: () -> InputStream, restart: suspend () -> Unit) = withContext(Dispatchers.IO) {
        val pending = pendingFile(context)
        val directory = context.getDatabasePath(DatabaseService.DATABASE_NAME).parentFile
        val candidate = File.createTempFile("restore-", ".db", directory)
        try {
            val caller = currentCoroutineContext()
            copyBackup(openInput, candidate)
            caller.ensureActive()

            validateAndMigrate(context, candidate)
            caller.ensureActive()
            // Publish only a closed, validated database. The live instance stays usable until restart.
            moveAtomically(candidate, pending)
        } finally {
            context.deleteDatabase(candidate.name)
        }

        // Once published, either restart or discard the request before returning to the UI.
        withContext(NonCancellable) {
            try {
                restart()
            } catch (e: Exception) {
                pending.delete()
                throw e
            }
        }
    }

    private suspend fun copyBackup(openInput: () -> InputStream, candidate: File) {
        val caller = currentCoroutineContext()
        runInterruptible {
            DataInputStream(openInput()).use { input ->
                val header = ByteArray(sqliteHeader.size)
                input.readFully(header)
                require(header.contentEquals(sqliteHeader))
                candidate.outputStream().use { output ->
                    output.write(header)
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    while (true) {
                        caller.ensureActive()
                        val count = input.read(buffer)
                        if (count < 0) break
                        output.write(buffer, 0, count)
                    }
                }
            }
        }
    }

    /** Called once on the first database access in the new process, before any Room connection opens. */
    fun installPending(context: Context): Boolean {
        val pending = pendingFile(context)
        if (!pending.isFile) return true
        return try {
            val target = context.getDatabasePath(DatabaseService.DATABASE_NAME)
            DatabaseService.prepareForReplacement(target)
            moveAtomically(pending, target)
            true
        } catch (_: Exception) {
            // Do not retry a failed restore on a later launch after new transactions have been saved.
            pending.delete()
            false
        }
    }

    private fun moveAtomically(source: File, target: File) {
        Files.move(source.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
    }

    private suspend fun validateAndMigrate(context: Context, candidate: File) {
        val identity = inspect(candidate)
        currentCoroutineContext().ensureActive()
        val staged = DatabaseService.databaseBuilder(context, candidate.name)
            .setJournalMode(RoomDatabase.JournalMode.TRUNCATE)
            .build()
        try {
            // Force migrations and schema validation before touching the live database.
            val db = staged.openHelper.writableDatabase
            if (identity != null) {
                db.query("SELECT identity_hash FROM room_master_table WHERE id = 42").use {
                    require(it.moveToFirst())
                    require(it.getString(0) == identity)
                }
            }
            staged.settingsDao().selectSettingsOnce()
            db.query("PRAGMA foreign_key_check").use { require(!it.moveToFirst()) }
            db.query("PRAGMA integrity_check(1)").use {
                require(it.moveToFirst())
                require(it.getString(0) == "ok")
            }
        } finally {
            staged.close()
        }
    }

    /** Returns the identity to compare with Room's regenerated hash for an already-current backup. */
    private fun inspect(file: File): String? {
        val flags = SQLiteDatabase.OPEN_READWRITE or SQLiteDatabase.NO_LOCALIZED_COLLATORS
        SQLiteDatabase.openDatabase(file.path, null, flags).use { db ->
            db.execSQL("PRAGMA trusted_schema = OFF")
            val version = db.version
            if (version !in 1..AppDatabase.VERSION) throw UnsupportedVersion()
            db.rawQuery("PRAGMA page_count", null).use {
                require(it.moveToFirst())
                require(it.getLong(0) * db.pageSize == file.length())
            }
            val tables = mutableSetOf<String>()
            db.rawQuery("SELECT type, name, sql FROM sqlite_master WHERE type != 'index'", null).use {
                while (it.moveToNext()) {
                    // The app has no persistent triggers, views or virtual tables.
                    require(it.getString(0) == "table" && it.getString(2).startsWith("CREATE TABLE", ignoreCase = true))
                    val name = it.getString(1)
                    if (name != "android_metadata" && !name.startsWith("sqlite_")) tables.add(name)
                }
            }
            require(tables == tablesFor(version))
            require(db.isDatabaseIntegrityOk)
            db.rawQuery("PRAGMA foreign_key_check", null).use { require(!it.moveToFirst()) }

            // Migration 22 -> 23 creates the settings row for older backups that lacked it.
            if (version >= 23) {
                db.rawQuery("SELECT 1 FROM SETTINGS WHERE ID = 1", null).use { require(it.moveToFirst()) }
            }
            val identity = db.rawQuery("SELECT identity_hash FROM room_master_table WHERE id = 42", null).use {
                require(it.moveToFirst())
                requireNotNull(it.getString(0))
            }
            if (version < AppDatabase.VERSION) return null

            // A matching stored hash alone does not prove that the columns and indices still exist.
            // Without the marker Room validates the actual schema and recreates the marker.
            db.execSQL("DROP TABLE room_master_table")
            return identity
        }
    }

    internal fun tablesFor(version: Int) = buildSet {
        addAll(listOf("room_master_table", "ACCOUNT", "ACCOUNT_GROUP", "CATEGORY", "SETTINGS", "TRANSACTIONS"))
        if (version >= 2) add("SCHEDULED_TRANSACTIONS")
        if (version >= 3) add("FX_RATE")
        if (version >= 6) add("FX_RATE_OVERRIDE")
        if (version >= 11) add("HOLIDAY_CALENDAR")
        if (version >= 15) add("BANK_NOTIFICATION")
        if (version in 15..16) add("BANK_NOTIFICATION_SOURCE")
        if (version >= 16) add("NOTIFICATION_RULE")
        if (version >= 17) add("NOTIFICATION_CHANNEL")
        if (version in 17..22) add("NOTIFICATION_IMPORT")
    }
}
