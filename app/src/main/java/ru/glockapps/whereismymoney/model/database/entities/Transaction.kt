package ru.glockapps.whereismymoney.model.database.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.LocalDateTime

@Entity("TRANSACTIONS")
data class Transaction(
    @PrimaryKey(true) @ColumnInfo("ID") val id: Int = 0,
    @ColumnInfo("ACCOUNT_ID") val accountId: Int,
    @ColumnInfo("TYPE") val type: String,
    @ColumnInfo("AMOUNT") val amount: Double,
    @ColumnInfo("CURRENCY") val currency: String,
    @ColumnInfo("COUNTERPARTY_ID") val creditLimit: Int,
    @ColumnInfo("CREATION_TIME") val creationTime: LocalDateTime,
    @ColumnInfo("COMMENT") val comment: String,
)
