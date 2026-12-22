package ru.glockapps.whereismymoney.model.database.entities

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import ru.glockapps.whereismymoney.model.enums.transaction.DecimalSeparator
import ru.glockapps.whereismymoney.model.enums.transaction.TransactionType
import java.math.BigDecimal
import java.time.LocalDateTime
import java.util.Currency

@Entity(tableName = "NOTIFICATION_IMPORT")
data class NotificationImportSettings(
    @PrimaryKey @ColumnInfo("ID") val id: Int = 1,
    @ColumnInfo("ENABLED") val enabled: Boolean,
    @ColumnInfo("SMS_ENABLED", defaultValue = "0") val smsEnabled: Boolean = false,
)

@Entity(
    tableName = "NOTIFICATION_CHANNEL",
    foreignKeys = [
        ForeignKey(
            entity = Account::class,
            parentColumns = ["ID"],
            childColumns = ["ACCOUNT_ID"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = Account::class,
            parentColumns = ["ID"],
            childColumns = ["TARGET_ACCOUNT_ID"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("ACCOUNT_ID"), Index("TARGET_ACCOUNT_ID"), Index(value = ["NAME"], unique = true)],
)
data class BankChannel(
    @PrimaryKey(autoGenerate = true) @ColumnInfo("ID") val id: Int = 0,
    @ColumnInfo("NAME") val name: String = "",
    @ColumnInfo("TYPE") val type: TransactionType = TransactionType.EXPENSE,
    @ColumnInfo("PATTERN") val pattern: String = "",
    @ColumnInfo("ACCOUNT_ID") val accountId: Int = 0,
    @ColumnInfo("PRIORITY") val priority: Long = 0,
    @ColumnInfo("DECIMAL_SEPARATOR", defaultValue = "AUTO") val decimalSeparator: DecimalSeparator = DecimalSeparator.AUTO,
    @ColumnInfo("TARGET_ACCOUNT_ID") val targetAccountId: Int? = null,
) {
    fun hasActiveAccounts(activeIds: Set<Int>): Boolean {
        if (accountId !in activeIds) return false
        if (type != TransactionType.TRANSFER) return targetAccountId == null
        return targetAccountId != null && targetAccountId != accountId && targetAccountId in activeIds
    }
}

data class ActiveBankChannel(
    @Embedded val channel: BankChannel,
    @ColumnInfo("CURRENCY") val currency: Currency,
    @ColumnInfo("TARGET_CURRENCY") val targetCurrency: Currency? = null,
)

@Entity(
    tableName = "BANK_NOTIFICATION",
    foreignKeys = [
        ForeignKey(
            entity = Account::class,
            parentColumns = ["ID"],
            childColumns = ["ACCOUNT_ID"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = Account::class,
            parentColumns = ["ID"],
            childColumns = ["TARGET_ACCOUNT_ID"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("ACCOUNT_ID"), Index("TARGET_ACCOUNT_ID")],
)
data class BankNotification(
    @PrimaryKey @ColumnInfo("ID") val id: String,
    @ColumnInfo("PACKAGE_NAME") val packageName: String,
    @ColumnInfo("POSTED_AT") val postedAt: LocalDateTime,
    // Clearing the draft leaves only a receipt to recognize repeated deliveries.
    @Embedded val draft: BankDraft?,
)

data class BankDraft(
    @ColumnInfo("ACCOUNT_ID") val accountId: Int,
    @ColumnInfo("TYPE") val type: TransactionType,
    @ColumnInfo("AMOUNT") val amount: BigDecimal,
    @ColumnInfo("CURRENCY") val currency: Currency,
    @ColumnInfo("MERCHANT") val merchant: String,
    @ColumnInfo("SUGGESTED_CATEGORY_ID") val suggestedCategoryId: Int? = null,
    @ColumnInfo("SUGGESTED_SUBCATEGORY_ID") val suggestedSubcategoryId: Int? = null,
    @ColumnInfo("TARGET_ACCOUNT_ID") val targetAccountId: Int? = null,
    @ColumnInfo("TARGET_CURRENCY") val targetCurrency: Currency? = null,
)
