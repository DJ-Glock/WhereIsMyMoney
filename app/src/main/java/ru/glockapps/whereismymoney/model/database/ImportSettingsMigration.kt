package ru.glockapps.whereismymoney.model.database

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

object ImportSettingsMigration : Migration(22, 23) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE SETTINGS ADD COLUMN IMPORT_NOTIFICATIONS INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE SETTINGS ADD COLUMN IMPORT_SMS INTEGER NOT NULL DEFAULT 0")

        // The default row callback runs after migrations. Older databases may have no import row.
        db.execSQL("INSERT OR IGNORE INTO SETTINGS (ID) VALUES (1)")
        db.execSQL(
            """
            UPDATE SETTINGS SET
                IMPORT_NOTIFICATIONS = COALESCE((SELECT ENABLED FROM NOTIFICATION_IMPORT WHERE ID = 1), 0),
                IMPORT_SMS = COALESCE((SELECT SMS_ENABLED FROM NOTIFICATION_IMPORT WHERE ID = 1), 0)
            WHERE ID = 1
            """.trimIndent(),
        )
        db.execSQL("DROP TABLE NOTIFICATION_IMPORT")
    }
}
