package ru.glockapps.whereismymoney.model.database.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.LocalDate

@Entity("SCHEDULED_TRANSACTIONS")
data class ScheduledTransaction(
    @PrimaryKey(true) @ColumnInfo("ID") val id: Int = 0,
    @ColumnInfo("ACCOUNT_ID") val accountId: Int,
    @ColumnInfo("TYPE") val type: String,
    @ColumnInfo("AMOUNT") val amount: Double,
    @ColumnInfo("CURRENCY") val currency: String,
    @ColumnInfo("COUNTERPARTY_ID") val creditLimit: Int,
    @ColumnInfo("COMMENT") val comment: String,
    @ColumnInfo("NEXT_DATE") val nextDate: LocalDate,
    @ColumnInfo("REPEAT_EVERY") val repeatEvery: Int,
    @ColumnInfo("REPEAT_INTERVAL") val repeatInterval: Int,
    @ColumnInfo("REPEAT_COUNT") val repeatCount: Int,
)
