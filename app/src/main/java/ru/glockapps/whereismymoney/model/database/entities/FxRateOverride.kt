package ru.glockapps.whereismymoney.model.database.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.math.BigDecimal
import java.util.Currency

@Entity(
    tableName = "FX_RATE_OVERRIDE",
    indices = [Index(value = ["BASE_CCY", "TARGET_CCY"], unique = true)],
)
data class FxRateOverride(
    @PrimaryKey(true) @ColumnInfo("ID") val id: Int = 0,
    @ColumnInfo("BASE_CCY") val baseCcy: Currency,
    @ColumnInfo("TARGET_CCY") val targetCcy: Currency,
    @ColumnInfo("RATE") val rate: BigDecimal,
)
