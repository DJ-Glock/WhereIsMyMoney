package ru.glockapps.whereismymoney.model.database

import androidx.room.DeleteTable
import androidx.room.migration.AutoMigrationSpec
import androidx.sqlite.db.SupportSQLiteDatabase

// Old single-app bindings cannot authorize matching notifications from every app.
@DeleteTable(tableName = "BANK_NOTIFICATION_SOURCE")
class NotificationChannelMigration : AutoMigrationSpec

class MerchantPlaceholderMigration : AutoMigrationSpec {
    override fun onPostMigrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "UPDATE NOTIFICATION_CHANNEL SET PATTERN = replace(PATTERN, ?, ?) WHERE instr(PATTERN, ?) > 0",
            arrayOf("\$CATEGORY", "\$MERCHANT", "\$CATEGORY"),
        )
    }
}
