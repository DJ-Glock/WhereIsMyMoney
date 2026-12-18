package ru.glockapps.whereismymoney.model.database.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import java.time.LocalDate

@Entity(
    tableName = "HOLIDAY_CALENDAR",
    primaryKeys = ["DATE", "COUNTRY_CODE"],
    indices = [Index("COUNTRY_CODE")],
)
data class Holiday(
    @ColumnInfo("COUNTRY_CODE") val countryCode: String,
    @ColumnInfo("DATE") val date: LocalDate,
)
