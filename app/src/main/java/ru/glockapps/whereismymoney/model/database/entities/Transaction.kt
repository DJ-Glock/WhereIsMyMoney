package ru.glockapps.whereismymoney.model.database.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.LocalDate
import java.time.LocalDateTime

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
        Index("CREATION_DATE")
    ]
)
data class Transaction(
    @PrimaryKey(true) @ColumnInfo("ID") val id: Int = 0,
    @ColumnInfo("ACCOUNT_ID") val accountId: Int = 0,
    @ColumnInfo("CATEGORY_ID") val categoryId: Int = 0,
    @ColumnInfo("TARGET_ACCOUNT_ID") val targetAccountId: Int = 0,
    @ColumnInfo("TYPE") val type: String = "",
    @ColumnInfo("SOURCE_AMOUNT") val sourceAmount: Double = 0.0,
    @ColumnInfo("SOURCE_CURRENCY") val sourceCurrency: String = "",
    @ColumnInfo("TARGET_AMOUNT") val targetAmount: Double? = null,
    @ColumnInfo("TARGET_CURRENCY") val targetCurrency: Double? = null,
    @ColumnInfo("FX_RATE") val fxRate: Double? = null,
    @ColumnInfo("CREATION_DATE") val creationDate: LocalDate = LocalDate.now(),
    @ColumnInfo("CREATION_TIME") val creationTime: LocalDateTime = LocalDateTime.now(),
    @ColumnInfo("COMMENT") val comment: String = "",
)
