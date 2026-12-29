package ru.glockapps.whereismymoney.model.database

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File

internal object DatabaseBackup {
    /** Start only after the picker returns. No state from the launching activity is needed. */
    suspend fun save(context: Context, database: AppDatabase, destination: Uri) = withContext(Dispatchers.IO) {
        val snapshot = File.createTempFile("backup-", ".sqlite3", context.cacheDir)
        try {
            // Include committed WAL entries without closing Room or copying a changing database file.
            database.openHelper.writableDatabase.execSQL("VACUUM INTO ?", arrayOf(snapshot.path))
            ensureActive()
            check(snapshot.length() > 0)
            snapshot.inputStream().use { input ->
                checkNotNull(context.contentResolver.openOutputStream(destination, "wt")).use { output ->
                    check(input.copyTo(output) == snapshot.length())
                }
            }
        } finally {
            snapshot.delete()
        }
    }
}
