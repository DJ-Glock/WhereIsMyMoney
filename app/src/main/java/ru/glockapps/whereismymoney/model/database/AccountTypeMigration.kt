package ru.glockapps.whereismymoney.model.database

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

object AccountTypeMigration : Migration(13, 14) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("UPDATE ACCOUNT SET TYPE = 'CURRENT' WHERE TYPE = 'DEBT'")
    }
}
