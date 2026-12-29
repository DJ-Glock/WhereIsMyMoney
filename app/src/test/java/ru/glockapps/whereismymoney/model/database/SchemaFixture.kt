package ru.glockapps.whereismymoney.model.database

import android.database.sqlite.SQLiteDatabase
import org.json.JSONObject
import java.io.File

internal fun exportedSchema(version: Int): JSONObject {
    val schema = File("schemas/${AppDatabase::class.java.name}/$version.json")
    return JSONObject(schema.readText()).getJSONObject("database")
}

internal fun createSchema(db: SQLiteDatabase, version: Int) {
    val schema = exportedSchema(version)
    val tables = schema.getJSONArray("entities")
    for (i in 0 until tables.length()) {
        val table = tables.getJSONObject(i)
        fun create(sql: String) = db.execSQL(sql.replace("\${TABLE_NAME}", table.getString("tableName")))
        create(table.getString("createSql"))
        val indices = table.optJSONArray("indices") ?: continue
        for (j in 0 until indices.length()) create(indices.getJSONObject(j).getString("createSql"))
    }
    val setup = schema.getJSONArray("setupQueries")
    for (i in 0 until setup.length()) db.execSQL(setup.getString(i))
    db.version = version
}
