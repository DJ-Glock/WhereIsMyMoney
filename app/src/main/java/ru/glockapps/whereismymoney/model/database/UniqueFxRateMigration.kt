package ru.glockapps.whereismymoney.model.database

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

object UniqueFxRateMigration : Migration(8, 9) {
    override fun migrate(db: SupportSQLiteDatabase) {
        // Keep the last inserted quote for each day and direction.
        db.execSQL(
            """
            DELETE FROM FX_RATE WHERE ID NOT IN (
                SELECT MAX(ID) FROM FX_RATE GROUP BY DATE, BASE_CCY, TARGET_CCY
            )
            """.trimIndent(),
        )
        db.execSQL(
            "CREATE UNIQUE INDEX index_FX_RATE_DATE_BASE_CCY_TARGET_CCY ON FX_RATE (DATE, BASE_CCY, TARGET_CCY)"
        )
    }
}
