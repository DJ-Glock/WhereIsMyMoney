package ru.glockapps.whereismymoney.model.database.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import ru.glockapps.whereismymoney.model.defaults.Constants.EMPTY_STRING
import java.time.LocalDateTime

@Entity("TRANSACTIONS")
data class Transaction(
    @PrimaryKey(true) @ColumnInfo("ID") val id: Int = 0,
    @ColumnInfo("ACCOUNT_ID") val accountId: Int = 0,
    @ColumnInfo("COUNTERPARTY_ID") val counterpartyId: Int = 0, // TODO: may be there should be ACC_ID and CAT_ID
    @ColumnInfo("TYPE") val type: String = EMPTY_STRING,
    @ColumnInfo("SOURCE_AMOUNT") val sourceAmount: Double = 0.0,
    @ColumnInfo("SOURCE_CURRENCY") val sourceCurrency: String = EMPTY_STRING,
    @ColumnInfo("TARGET_AMOUNT") val targetAmount: Double? = null,
    @ColumnInfo("TARGET_CURRENCY") val targetCurrency: Double? = null,
    @ColumnInfo("FX_RATE") val fxRate: Double? = null,
    @ColumnInfo("CREATION_TIME") val creationTime: LocalDateTime = LocalDateTime.now(),
    @ColumnInfo("COMMENT") val comment: String = EMPTY_STRING,
)
