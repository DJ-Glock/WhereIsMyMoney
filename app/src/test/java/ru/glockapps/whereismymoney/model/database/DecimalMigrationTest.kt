package ru.glockapps.whereismymoney.model.database

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.runner.RunWith
import org.junit.Test
import org.robolectric.RobolectricTestRunner
import ru.glockapps.whereismymoney.model.database.entities.BankChannel
import ru.glockapps.whereismymoney.model.services.modules.DatabaseService
import java.io.File

@RunWith(RobolectricTestRunner::class)
class DecimalMigrationTest {
    private fun openDatabase(context: Context, name: String) =
        DatabaseService.databaseBuilder(context, name).allowMainThreadQueries().build()

    private fun assertImportDisabled(db: androidx.sqlite.db.SupportSQLiteDatabase) {
        db.query("SELECT IMPORT_NOTIFICATIONS, IMPORT_SMS FROM SETTINGS WHERE ID = 1").use {
            assertTrue(it.moveToFirst())
            assertEquals(0, it.getInt(0))
            assertEquals(0, it.getInt(1))
        }
    }

    private fun createSchema(db: SQLiteDatabase, version: Int) {
        val schema = File("schemas/${AppDatabase::class.java.name}/$version.json")
        val tables = JSONObject(schema.readText()).getJSONObject("database").getJSONArray("entities")
        for (i in 0 until tables.length()) {
            val table = tables.getJSONObject(i)
            fun create(sql: String) = db.execSQL(sql.replace("\${TABLE_NAME}", table.getString("tableName")))
            create(table.getString("createSql"))
            val indices = table.optJSONArray("indices") ?: continue
            for (j in 0 until indices.length()) create(indices.getJSONObject(j).getString("createSql"))
        }
        db.version = version
    }

    @Test
    fun `v22 moves each import flag independently and preserves other preferences`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "import-settings-migration-test.db"
        for (flags in listOf(null, 0 to 0, 0 to 1, 1 to 0, 1 to 1)) {
            context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null).use { db ->
                createSchema(db, 22)
                db.execSQL("INSERT INTO SETTINGS (ID, DEFAULT_CURRENCY_CODE, LOAD_FX_RATES) VALUES (1, 'USD', 0)")
                if (flags != null) {
                    db.execSQL(
                        "INSERT INTO NOTIFICATION_IMPORT (ID, ENABLED, SMS_ENABLED) VALUES (1, ?, ?)",
                        arrayOf(flags.first, flags.second),
                    )
                }
            }
            val room = openDatabase(context, name)
            try {
                val settings = room.settingsDao().selectSettingsOnce()
                assertEquals(flags?.first == 1, settings.importNotifications)
                assertEquals(flags?.second == 1, settings.importSms)
                assertEquals("USD", settings.defaultCurrency.currencyCode)
                assertFalse(settings.loadFxRates)
                room.openHelper.writableDatabase.query(
                    "SELECT 1 FROM sqlite_master WHERE type = 'table' AND name = 'NOTIFICATION_IMPORT'",
                ).use { assertFalse(it.moveToFirst()) }
            } finally {
                room.close()
                context.deleteDatabase(name)
            }
        }
    }

    @Test
    fun `v17 renames only the channel placeholder`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "v17.db"
        context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null).use { db ->
            createSchema(db, 17)
            db.execSQL(
                """
                INSERT INTO ACCOUNT
                (ID, NAME, CURRENCY, TYPE, INITIAL_BALANCE, BALANCE, CREDIT_LIMIT, OPEN_TIME, IS_HIDDEN, POSITION, ICON_NAME, COLOR)
                VALUES (1, 'Main', 'EUR', 'CURRENT', '0', '20', '0', 0, 0, 0, '', 0)
                """.trimIndent(),
            )
            db.execSQL(
                "INSERT INTO NOTIFICATION_CHANNEL (NAME, TYPE, PATTERN, ACCOUNT_ID, PRIORITY) " +
                    "VALUES ('\$CATEGORY', 'EXPENSE', 'Paid \$AMOUNT to \$CATEGORY.', 1, 1), " +
                    "('Other', 'REFUND', 'Refund \$AMOUNT from .*', 1, 2)",
            )
        }
        val room = openDatabase(context, name)
        try {
            room.openHelper.writableDatabase.query("SELECT NAME, PATTERN FROM NOTIFICATION_CHANNEL ORDER BY PRIORITY").use {
                assertTrue(it.moveToFirst())
                assertEquals("\$CATEGORY", it.getString(0))
                assertEquals("Paid \$AMOUNT to \$MERCHANT.", it.getString(1))
                assertTrue(it.moveToNext())
                assertEquals("Refund \$AMOUNT from .*", it.getString(1))
            }
        } finally {
            room.close()
            context.deleteDatabase(name)
        }
    }

    @Test
    fun `version 15 discards the old binding but keeps drafts without assigning a category`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "notification-rules-migration.db"
        context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null).use { db ->
            createSchema(db, 15)
            db.execSQL(
                """
                INSERT INTO ACCOUNT
                (ID, NAME, CURRENCY, TYPE, INITIAL_BALANCE, BALANCE, CREDIT_LIMIT, OPEN_TIME, IS_HIDDEN, POSITION, ICON_NAME, COLOR)
                VALUES (1, 'Main', 'EUR', 'CURRENT', '0', '20', '0', 0, 0, 0, '', 0)
                """.trimIndent(),
            )
            db.execSQL("INSERT INTO BANK_NOTIFICATION_SOURCE (PACKAGE_NAME, ACCOUNT_ID, ENABLED) VALUES ('bank', 1, 1)")
            db.execSQL(
                """
                INSERT INTO BANK_NOTIFICATION (ID, PACKAGE_NAME, POSTED_AT, ACCOUNT_ID, TYPE, AMOUNT, CURRENCY, MERCHANT)
                VALUES ('draft', 'bank', 0, 1, 'EXPENSE', '1.23', 'EUR', 'Store')
                """.trimIndent(),
            )
        }
        val room = openDatabase(context, name)
        try {
            val db = room.openHelper.writableDatabase
            db.query("SELECT * FROM NOTIFICATION_RULE").use { assertFalse(it.moveToFirst()) }
            db.query("SELECT * FROM NOTIFICATION_CHANNEL").use { assertFalse(it.moveToFirst()) }
            assertImportDisabled(db)
            db.query("SELECT MERCHANT, SUGGESTED_CATEGORY_ID, SUGGESTED_SUBCATEGORY_ID FROM BANK_NOTIFICATION").use {
                assertTrue(it.moveToFirst())
                assertEquals("Store", it.getString(0))
                assertTrue(it.isNull(1))
                assertTrue(it.isNull(2))
            }
        } finally {
            room.close()
            context.deleteDatabase(name)
        }
    }

    @Test
    fun `v16 keeps drafts and rules but resets import`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "v16.db"
        context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null).use { db ->
            createSchema(db, 16)
            db.execSQL(
                """
                INSERT INTO ACCOUNT
                (ID, NAME, CURRENCY, TYPE, INITIAL_BALANCE, BALANCE, CREDIT_LIMIT, OPEN_TIME, IS_HIDDEN, POSITION, ICON_NAME, COLOR)
                VALUES (1, 'Main', 'EUR', 'CURRENT', '0', '20', '0', 0, 0, 0, '', 0)
                """.trimIndent(),
            )
            db.execSQL("INSERT INTO BANK_NOTIFICATION_SOURCE VALUES ('de.number26.android', 1, 1)")
            db.execSQL(
                "INSERT INTO CATEGORY (ID, NAME, TYPE, POSITION, ICON_NAME, COLOR, ARCHIVED) " +
                    "VALUES (9, 'Food', 'EXPENSE', 0, '', 0, 0)",
            )
            db.execSQL("INSERT INTO NOTIFICATION_RULE (PATTERN, CATEGORY_ID, PRIORITY) VALUES ('LEDO', 9, 1)")
            db.execSQL(
                "INSERT INTO BANK_NOTIFICATION (ID, PACKAGE_NAME, POSTED_AT, ACCOUNT_ID, TYPE, AMOUNT, " +
                    "CURRENCY, MERCHANT, SUGGESTED_CATEGORY_ID) VALUES ('draft', 'bank', 0, 1, 'EXPENSE', '1', 'EUR', 'LEDO', 9)",
            )
        }
        val room = openDatabase(context, name)
        try {
            val db = room.openHelper.writableDatabase
            db.query("SELECT * FROM NOTIFICATION_CHANNEL").use { assertFalse(it.moveToFirst()) }
            assertImportDisabled(db)
            db.query("SELECT * FROM NOTIFICATION_RULE WHERE CATEGORY_ID = 9 AND PATTERN = 'LEDO'").use {
                assertTrue(it.moveToFirst())
            }
            db.query("SELECT * FROM BANK_NOTIFICATION WHERE ID = 'draft' AND SUGGESTED_CATEGORY_ID = 9").use {
                assertTrue(it.moveToFirst())
            }
        } finally {
            room.close()
            context.deleteDatabase(name)
        }
    }

    @Test
    fun `v20 preserves single account channels and drafts`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "v20.db"
        context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null).use { db ->
            createSchema(db, 20)
            db.execSQL(
                """
                INSERT INTO ACCOUNT
                (ID, NAME, CURRENCY, TYPE, INITIAL_BALANCE, BALANCE, CREDIT_LIMIT, OPEN_TIME, IS_HIDDEN, POSITION, ICON_NAME, COLOR)
                VALUES (1, 'Main', 'EUR', 'CURRENT', '0', '20', '0', 0, 0, 0, '', 0)
                """.trimIndent(),
            )
            db.execSQL(
                "INSERT INTO NOTIFICATION_CHANNEL (NAME, TYPE, PATTERN, ACCOUNT_ID, PRIORITY) " +
                    "VALUES ('Card', 'EXPENSE', 'Paid \$AMOUNT EUR', 1, 1)",
            )
            db.execSQL(
                "INSERT INTO BANK_NOTIFICATION (ID, PACKAGE_NAME, POSTED_AT, ACCOUNT_ID, TYPE, AMOUNT, CURRENCY, MERCHANT) " +
                    "VALUES ('draft', 'bank', 0, 1, 'EXPENSE', '1.23', 'EUR', 'Store')",
            )
            db.execSQL("INSERT INTO NOTIFICATION_IMPORT (ID, ENABLED, SMS_ENABLED) VALUES (1, 1, 1)")
        }
        val room = openDatabase(context, name)
        try {
            val dao = room.bankNotificationDao()
            val active = dao.activeChannels().single()
            assertEquals("Card", active.channel.name)
            assertEquals(null, active.channel.targetAccountId)
            val draft = requireNotNull(dao.reviewableById("draft")?.draft)
            assertEquals("Store", draft.merchant)
            assertEquals(null, draft.targetAccountId)
            assertEquals(null, draft.targetCurrency)
        } finally {
            room.close()
            context.deleteDatabase(name)
        }
        Unit
    }

    @Test
    fun `version 19 keeps channels and detects their decimal separator automatically`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "v19.db"
        context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null).use { db ->
            createSchema(db, 19)
            db.execSQL(
                """
                INSERT INTO ACCOUNT
                (ID, NAME, CURRENCY, TYPE, INITIAL_BALANCE, BALANCE, CREDIT_LIMIT, OPEN_TIME, IS_HIDDEN, POSITION, ICON_NAME, COLOR)
                VALUES (1, 'Main', 'EUR', 'CURRENT', '0', '20', '0', 0, 0, 0, '', 0)
                """.trimIndent(),
            )
            db.execSQL("INSERT INTO NOTIFICATION_CHANNEL VALUES (7, 'Card', 'EXPENSE', 'Paid \$AMOUNT EUR', 1, 3)")
            db.execSQL("INSERT INTO NOTIFICATION_IMPORT (ID, ENABLED, SMS_ENABLED) VALUES (1, 1, 1)")
        }
        val room = openDatabase(context, name)
        try {
            val dao = room.bankNotificationDao()
            assertEquals(listOf(BankChannel(7, "Card", pattern = "Paid \$AMOUNT EUR", accountId = 1, priority = 3)), dao.channels())
            val settings = room.settingsDao().selectSettingsOnce()
            assertTrue(settings.importNotifications)
            assertTrue(settings.importSms)
        } finally {
            room.close()
            context.deleteDatabase(name)
        }
        Unit
    }

    @Test
    fun `version 14 upgrade leaves bank import off and preserves existing settings`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "bank-import-migration-test.db"
        context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null).use { db ->
            createSchema(db, 14)
            db.execSQL("INSERT INTO SETTINGS (ID, DEFAULT_CURRENCY_CODE) VALUES (1, 'USD')")
        }
        val room = openDatabase(context, name)
        try {
            val db = room.openHelper.writableDatabase
            db.query("SELECT DEFAULT_CURRENCY_CODE, LOAD_FX_RATES FROM SETTINGS WHERE ID = 1").use {
                assertTrue(it.moveToFirst())
                assertEquals("USD", it.getString(0))
                assertEquals(1, it.getInt(1))
            }
            db.query("SELECT * FROM NOTIFICATION_CHANNEL").use { assertFalse(it.moveToFirst()) }
            db.query("SELECT * FROM BANK_NOTIFICATION").use { assertFalse(it.moveToFirst()) }
        } finally {
            room.close()
            context.deleteDatabase(name)
        }
    }

    @Test
    fun `version 11 holidays remain holidays and omitted flags default to true`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "holiday-migration-test.db"
        context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null).use { db ->
            createSchema(db, 11)
            db.execSQL("INSERT INTO SETTINGS (ID, SHOW_ARCHIVED_ACCOUNTS) VALUES (1, 1)")
            db.execSQL("INSERT INTO HOLIDAY_CALENDAR (COUNTRY_CODE, DATE) VALUES ('DE', 20000)")
        }
        val room = openDatabase(context, name)
        try {
            val db = room.openHelper.writableDatabase
            db.execSQL("INSERT INTO HOLIDAY_CALENDAR (COUNTRY_CODE, DATE) VALUES ('DE', 20001)")
            db.query("SELECT HIDE_PAST_HOLIDAYS, SHOW_ARCHIVED_ACCOUNTS FROM SETTINGS WHERE ID = 1").use {
                assertTrue(it.moveToFirst())
                assertEquals(1, it.getInt(0))
                assertEquals(1, it.getInt(1))
            }
            db.query("SELECT COUNT(*) FROM HOLIDAY_CALENDAR WHERE IS_HOLIDAY = 1").use {
                assertTrue(it.moveToFirst())
                assertEquals(2, it.getInt(0))
            }
        } finally {
            room.close()
            context.deleteDatabase(name)
        }
    }

    @Test
    fun `version 13 debt accounts are stored as current without affecting other accounts`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "account-type-migration-test.db"
        context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null).use { db ->
            createSchema(db, 13)
            db.execSQL("INSERT INTO ACCOUNT_GROUP VALUES (0,'',0,0)")
            db.execSQL(
                """
                INSERT INTO ACCOUNT
                    (ID, NAME, CURRENCY, TYPE, INITIAL_BALANCE, BALANCE, CREDIT_LIMIT, OPEN_TIME, IS_HIDDEN, POSITION, ICON_NAME, COLOR)
                VALUES
                    (1, 'Debt account', 'EUR', 'DEBT', '0', '-12.34', '0', 0, 0, 0, '', 0),
                    (2, 'Credit account', 'EUR', 'CREDIT', '0', '20', '100', 0, 0, 0, '', 0),
                    (3, 'Current account', 'EUR', 'CURRENT', '0', '30', '0', 0, 0, 0, '', 0)
                """.trimIndent(),
            )
        }
        val room = openDatabase(context, name)
        try {
            val database = room.openHelper.writableDatabase
            assertEquals(23, database.version)
            database.query("SELECT TYPE, BALANCE FROM ACCOUNT ORDER BY ID").use { cursor ->
                for ((type, balance) in listOf("CURRENT" to "-12.34", "CREDIT" to "20", "CURRENT" to "30")) {
                    assertTrue(cursor.moveToNext())
                    assertEquals(type, cursor.getString(0))
                    assertEquals(balance, cursor.getString(1))
                }
                assertFalse(cursor.moveToNext())
            }
        } finally {
            room.close()
            context.deleteDatabase(name)
        }
    }

    @Test
    fun `upgrade keeps transfers schedules rates nullable values and foreign keys`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "decimal-migration-test.db"
        context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null).use { db ->
            createSchema(db, 7)
            db.execSQL("INSERT INTO ACCOUNT_GROUP VALUES (0,'',0,0)")
            db.execSQL("INSERT INTO ACCOUNT VALUES (1,'A','EUR','CURRENT',0,-2.35,100,0,NULL,0,0,0,'',0)")
            db.execSQL("INSERT INTO ACCOUNT VALUES (2,'B','USD','CURRENT',0,3.01,0,0,NULL,0,0,0,'',0)")
            db.execSQL("INSERT INTO TRANSACTIONS VALUES (1,1,NULL,2,'TRANSFER',2.35,'EUR',3.01,'USD',NULL,0,0,'')")
            db.execSQL("""
                INSERT INTO SCHEDULED_TRANSACTIONS VALUES
                (2,1,NULL,NULL,'EXPENSE',0.01,'EUR',NULL,'EUR',NULL,'',0,0,1,'MONTH','SAME_DAY',0,NULL)
            """.trimIndent())
            db.execSQL("INSERT INTO FX_RATE VALUES (1,0,'USD','EUR',0.8)")
            db.execSQL("INSERT INTO FX_RATE VALUES (2,0,'USD','EUR',0.00000001)")
            db.execSQL("INSERT INTO FX_RATE VALUES (3,0,'EUR','USD',2)")
            db.execSQL("INSERT INTO FX_RATE VALUES (4,1,'USD','EUR',0.9)")
            db.execSQL("INSERT INTO FX_RATE_OVERRIDE VALUES (1,'USD','EUR',0.91234567)")
            db.execSQL("UPDATE sqlite_sequence SET seq=42 WHERE name='TRANSACTIONS'")
        }
        val room = openDatabase(context, name)
        try {
            val db = room.openHelper.writableDatabase
            fun scalar(sql: String) = db.query(sql).use { cursor ->
                assertTrue(cursor.moveToFirst())
                cursor.getString(0)
            }
            assertEquals("-2.35", scalar("SELECT BALANCE FROM ACCOUNT WHERE ID=1"))
            assertEquals("2", scalar("SELECT COUNT(*) FROM ACCOUNT WHERE COUNTRY_CODE IS NULL"))
            assertEquals("0", scalar("SELECT COUNT(*) FROM HOLIDAY_CALENDAR"))
            assertEquals("COUNTRY_CODE", scalar("SELECT name FROM pragma_index_info('index_HOLIDAY_CALENDAR_COUNTRY_CODE')"))
            assertEquals("text", scalar("SELECT typeof(SOURCE_AMOUNT) FROM TRANSACTIONS"))
            assertEquals("3.01", scalar("SELECT TARGET_AMOUNT FROM TRANSACTIONS WHERE FX_RATE IS NULL"))
            assertEquals("0.01", scalar("SELECT SOURCE_AMOUNT FROM SCHEDULED_TRANSACTIONS WHERE TARGET_AMOUNT IS NULL"))
            assertEquals("3", scalar("SELECT COUNT(*) FROM FX_RATE"))
            assertEquals("2", scalar("SELECT ID FROM FX_RATE WHERE DATE=0 AND BASE_CCY='USD'"))
            val retained = scalar("SELECT RATE FROM FX_RATE WHERE ID=2").toBigDecimal()
            assertEquals(0, "0.00000001".toBigDecimal().compareTo(retained))
            db.execSQL("INSERT OR IGNORE INTO FX_RATE VALUES (5,0,'USD','EUR','0.75')")
            assertEquals("3", scalar("SELECT COUNT(*) FROM FX_RATE"))
            assertEquals("0.91234567", scalar("SELECT RATE FROM FX_RATE_OVERRIDE"))
            assertEquals("42", scalar("SELECT seq FROM sqlite_sequence WHERE name='TRANSACTIONS'"))
            db.query("PRAGMA foreign_key_check").use { assertFalse(it.moveToFirst()) }
            db.execSQL("DELETE FROM ACCOUNT WHERE ID=2")
            assertEquals("0", scalar("SELECT count(*) FROM TRANSACTIONS"))
        } finally {
            room.close()
            context.deleteDatabase(name)
        }
    }
}
