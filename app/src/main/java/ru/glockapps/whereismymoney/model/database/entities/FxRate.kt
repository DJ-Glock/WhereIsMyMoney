package ru.glockapps.whereismymoney.model.database.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable
import ru.glockapps.whereismymoney.common.models.currency.PriceFormatter.DEFAULT_CURRENCY
import ru.glockapps.whereismymoney.model.serializers.CurrencyAsStringSerializer
import java.math.BigDecimal
import java.time.LocalDate
import java.util.Currency

@Entity(
    tableName = "FX_RATE",
    indices = [
        Index("BASE_CCY"),
        Index("TARGET_CCY"),
        Index("DATE"),
        Index(value = ["DATE", "BASE_CCY", "TARGET_CCY"], unique = true),
    ],
)
data class FxRate(
    @PrimaryKey(true) @ColumnInfo("ID") val id: Long = 0,
    @ColumnInfo("DATE") val date: LocalDate = LocalDate.now(),
    @ColumnInfo("BASE_CCY") @Serializable(CurrencyAsStringSerializer::class) val baseCcy: Currency = DEFAULT_CURRENCY,
    @ColumnInfo(
        "TARGET_CCY",
    ) @Serializable(CurrencyAsStringSerializer::class) val targetCcy: Currency = DEFAULT_CURRENCY,
    @ColumnInfo("RATE") val rate: BigDecimal = BigDecimal.ONE,
)
