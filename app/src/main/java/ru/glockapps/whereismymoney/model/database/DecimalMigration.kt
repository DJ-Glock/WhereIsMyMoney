package ru.glockapps.whereismymoney.model.database

import android.database.Cursor
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import java.math.BigDecimal

/** Rebuild the five REAL-backed tables in Room's upgrade transaction. */
object DecimalMigration : Migration(7, 8) {
    override fun migrate(db: SupportSQLiteDatabase) {
        // Rename the parent first so the legacy foreign keys follow it. Drop children first below.
        val tables = listOf("ACCOUNT", "FX_RATE", "FX_RATE_OVERRIDE", "SCHEDULED_TRANSACTIONS", "TRANSACTIONS")
        for (table in tables) db.execSQL("ALTER TABLE $table RENAME TO ${table}_old")

        db.execSQL(
            """
            CREATE TABLE ACCOUNT (
                ID INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                NAME TEXT NOT NULL,
                CURRENCY TEXT NOT NULL,
                TYPE TEXT NOT NULL,
                INITIAL_BALANCE TEXT NOT NULL,
                BALANCE TEXT NOT NULL,
                CREDIT_LIMIT TEXT NOT NULL,
                OPEN_TIME INTEGER NOT NULL,
                CLOSE_TIME INTEGER,
                IS_HIDDEN INTEGER NOT NULL,
                GROUP_ID INTEGER NOT NULL DEFAULT 0,
                POSITION INTEGER NOT NULL,
                ICON_NAME TEXT NOT NULL,
                COLOR INTEGER NOT NULL,
                FOREIGN KEY(GROUP_ID) REFERENCES ACCOUNT_GROUP(ID) ON UPDATE NO ACTION ON DELETE SET DEFAULT
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE FX_RATE (
                ID INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                DATE INTEGER NOT NULL,
                BASE_CCY TEXT NOT NULL,
                TARGET_CCY TEXT NOT NULL,
                RATE TEXT NOT NULL)
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE FX_RATE_OVERRIDE (
                ID INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                BASE_CCY TEXT NOT NULL,
                TARGET_CCY TEXT NOT NULL,
                RATE TEXT NOT NULL)
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE SCHEDULED_TRANSACTIONS (
                ID INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                ACCOUNT_ID INTEGER NOT NULL,
                CATEGORY_ID INTEGER,
                TARGET_ACCOUNT_ID INTEGER,
                TYPE TEXT NOT NULL,
                SOURCE_AMOUNT TEXT NOT NULL,
                SOURCE_CURRENCY TEXT NOT NULL,
                TARGET_AMOUNT TEXT,
                TARGET_CURRENCY TEXT NOT NULL,
                FX_RATE TEXT,
                COMMENT TEXT NOT NULL,
                PLANNED_NEXT_DATE INTEGER NOT NULL,
                REAL_NEXT_DATE INTEGER NOT NULL,
                INTERVAL INTEGER NOT NULL,
                INTERVAL_TYPE TEXT NOT NULL,
                HOLIDAY_STRATEGY TEXT NOT NULL,
                COUNT INTEGER NOT NULL,
                PLANNED_DAY_OF_MONTH INTEGER,
                FOREIGN KEY(ACCOUNT_ID) REFERENCES ACCOUNT(ID) ON UPDATE NO ACTION ON DELETE CASCADE,
                FOREIGN KEY(TARGET_ACCOUNT_ID) REFERENCES ACCOUNT(ID) ON UPDATE NO ACTION ON DELETE CASCADE,
                FOREIGN KEY(CATEGORY_ID) REFERENCES CATEGORY(ID) ON UPDATE NO ACTION ON DELETE CASCADE
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE TRANSACTIONS (
                ID INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                ACCOUNT_ID INTEGER NOT NULL,
                CATEGORY_ID INTEGER,
                TARGET_ACCOUNT_ID INTEGER,
                TYPE TEXT NOT NULL,
                SOURCE_AMOUNT TEXT NOT NULL,
                SOURCE_CURRENCY TEXT NOT NULL,
                TARGET_AMOUNT TEXT,
                TARGET_CURRENCY TEXT NOT NULL,
                FX_RATE TEXT,
                CREATION_DATE INTEGER NOT NULL,
                CREATION_TIME INTEGER NOT NULL,
                COMMENT TEXT NOT NULL,
                FOREIGN KEY(ACCOUNT_ID) REFERENCES ACCOUNT(ID) ON UPDATE NO ACTION ON DELETE CASCADE,
                FOREIGN KEY(TARGET_ACCOUNT_ID) REFERENCES ACCOUNT(ID) ON UPDATE NO ACTION ON DELETE CASCADE,
                FOREIGN KEY(CATEGORY_ID) REFERENCES CATEGORY(ID) ON UPDATE NO ACTION ON DELETE CASCADE
            )
            """.trimIndent()
        )

        for (table in tables) {
            copyRows(db, table)
            // Do not reuse IDs of previously deleted rows.
            db.execSQL("""
                INSERT INTO sqlite_sequence(name, seq)
                SELECT '$table', seq FROM sqlite_sequence WHERE name = '${table}_old'
                AND NOT EXISTS (SELECT 1 FROM sqlite_sequence WHERE name = '$table')
            """.trimIndent())
            db.execSQL("""
                UPDATE sqlite_sequence SET seq = MAX(seq, COALESCE(
                    (SELECT seq FROM sqlite_sequence WHERE name = '${table}_old'), 0))
                WHERE name = '$table'
            """.trimIndent())
        }
        for (table in tables.asReversed()) db.execSQL("DROP TABLE ${table}_old")

        db.execSQL("CREATE INDEX index_ACCOUNT_GROUP_ID ON ACCOUNT (GROUP_ID)")
        db.execSQL("CREATE INDEX index_FX_RATE_BASE_CCY ON FX_RATE (BASE_CCY)")
        db.execSQL("CREATE INDEX index_FX_RATE_TARGET_CCY ON FX_RATE (TARGET_CCY)")
        db.execSQL("CREATE INDEX index_FX_RATE_DATE ON FX_RATE (DATE)")
        db.execSQL("CREATE UNIQUE INDEX index_FX_RATE_OVERRIDE_BASE_CCY_TARGET_CCY ON FX_RATE_OVERRIDE (BASE_CCY, TARGET_CCY)")
        db.execSQL("CREATE INDEX index_SCHEDULED_TRANSACTIONS_ACCOUNT_ID ON SCHEDULED_TRANSACTIONS (ACCOUNT_ID)")
        db.execSQL("CREATE INDEX index_SCHEDULED_TRANSACTIONS_CATEGORY_ID ON SCHEDULED_TRANSACTIONS (CATEGORY_ID)")
        db.execSQL("CREATE INDEX index_SCHEDULED_TRANSACTIONS_TARGET_ACCOUNT_ID ON SCHEDULED_TRANSACTIONS (TARGET_ACCOUNT_ID)")
        db.execSQL("CREATE INDEX index_SCHEDULED_TRANSACTIONS_TYPE ON SCHEDULED_TRANSACTIONS (TYPE)")
        db.execSQL("CREATE INDEX index_TRANSACTIONS_ACCOUNT_ID ON TRANSACTIONS (ACCOUNT_ID)")
        db.execSQL("CREATE INDEX index_TRANSACTIONS_CATEGORY_ID ON TRANSACTIONS (CATEGORY_ID)")
        db.execSQL("CREATE INDEX index_TRANSACTIONS_TARGET_ACCOUNT_ID ON TRANSACTIONS (TARGET_ACCOUNT_ID)")
        db.execSQL("CREATE INDEX index_TRANSACTIONS_TYPE ON TRANSACTIONS (TYPE)")
        db.execSQL("CREATE INDEX index_TRANSACTIONS_CREATION_DATE ON TRANSACTIONS (CREATION_DATE)")
    }

    private fun copyRows(db: SupportSQLiteDatabase, table: String) {
        db.query("SELECT * FROM ${table}_old").use { rows ->
            // Earlier auto-migrations may have appended columns in a different order.
            val columns = rows.columnNames.joinToString { "`$it`" }
            val placeholders = rows.columnNames.joinToString { "?" }
            db.compileStatement("INSERT INTO $table ($columns) VALUES ($placeholders)").use { insert ->
                while (rows.moveToNext()) {
                    for (i in 0 until rows.columnCount) {
                        val index = i + 1
                        when (rows.getType(i)) {
                            Cursor.FIELD_TYPE_NULL -> insert.bindNull(index)
                            Cursor.FIELD_TYPE_INTEGER -> insert.bindLong(index, rows.getLong(i))
                            // SQLite's CAST(REAL AS TEXT) can discard significant digits.
                            Cursor.FIELD_TYPE_FLOAT -> insert.bindString(
                                index, BigDecimal.valueOf(rows.getDouble(i)).toPlainString()
                            )
                            else -> insert.bindString(index, rows.getString(i))
                        }
                    }
                    insert.executeInsert()
                }
            }
        }
    }
}
