package ru.glockapps.whereismymoney.model.database.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable
import ru.glockapps.whereismymoney.common.ext.impliedRate
import ru.glockapps.whereismymoney.common.ext.isPositive
import ru.glockapps.whereismymoney.common.models.currency.PriceFormatter.DEFAULT_CURRENCY
import ru.glockapps.whereismymoney.model.enums.transaction.TransactionType
import ru.glockapps.whereismymoney.model.serializers.CurrencyAsStringSerializer
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Currency

@Entity(
    tableName = "TRANSACTIONS",
    foreignKeys = [
        ForeignKey(
            entity = Account::class,
            parentColumns = arrayOf("ID"),
            childColumns = arrayOf("ACCOUNT_ID"),
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = Account::class,
            parentColumns = arrayOf("ID"),
            childColumns = arrayOf("TARGET_ACCOUNT_ID"),
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = Category::class,
            parentColumns = arrayOf("ID"),
            childColumns = arrayOf("CATEGORY_ID"),
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index("ACCOUNT_ID"),
        Index("CATEGORY_ID"),
        Index("TARGET_ACCOUNT_ID"),
        Index("TYPE"),
        Index("CREATION_DATE"),
    ],
)
data class Transaction(
    @PrimaryKey(true) @ColumnInfo("ID") val id: Int = 0,
    @ColumnInfo("ACCOUNT_ID") val accountId: Int = 0,
    @ColumnInfo("CATEGORY_ID") val categoryId: Int? = null,
    @ColumnInfo("TARGET_ACCOUNT_ID") val targetAccountId: Int? = null,
    @ColumnInfo("TYPE") val type: TransactionType = TransactionType.EXPENSE,
    @ColumnInfo("SOURCE_AMOUNT") val sourceAmount: BigDecimal = BigDecimal.ZERO,
    @ColumnInfo("SOURCE_CURRENCY")
    @Serializable(CurrencyAsStringSerializer::class)
    val sourceCurrency: Currency = DEFAULT_CURRENCY,
    @ColumnInfo("TARGET_AMOUNT") val targetAmount: BigDecimal? = null,
    @ColumnInfo("TARGET_CURRENCY")
    @Serializable(CurrencyAsStringSerializer::class)
    val targetCurrency: Currency = DEFAULT_CURRENCY,
    @ColumnInfo("FX_RATE") val fxRate: BigDecimal? = null,
    @ColumnInfo("CREATION_DATE") val creationDate: LocalDate = LocalDate.now(),
    @ColumnInfo("CREATION_TIME") val creationTime: LocalDateTime = LocalDateTime.now(),
    @ColumnInfo("COMMENT") val comment: String = "",
)

/** Old transfers may only have amounts. Never use today's quote to reconstruct a historical rate. */
fun Transaction.transferRate(): BigDecimal? {
    if (type != TransactionType.TRANSFER || sourceCurrency == targetCurrency) return null
    return fxRate?.takeIf { it.isPositive() } ?: impliedRate(sourceAmount, targetAmount)
}

fun ScheduledTransaction.transferRate(): BigDecimal? {
    if (type != TransactionType.TRANSFER || sourceCurrency == targetCurrency) return null
    return fxRate?.takeIf { it.isPositive() } ?: impliedRate(sourceAmount, targetAmount)
}
