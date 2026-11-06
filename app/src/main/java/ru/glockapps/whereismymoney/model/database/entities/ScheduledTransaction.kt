package ru.glockapps.whereismymoney.model.database.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable
import ru.glockapps.whereismymoney.common.models.currency.PriceFormatter.DEFAULT_CURRENCY
import ru.glockapps.whereismymoney.model.enums.transaction.HolidayStrategy
import ru.glockapps.whereismymoney.model.enums.transaction.IntervalType
import ru.glockapps.whereismymoney.model.enums.transaction.TransactionType
import ru.glockapps.whereismymoney.model.serializers.CurrencyAsStringSerializer
import java.time.LocalDate
import java.util.Currency

@Entity(
    tableName = "SCHEDULED_TRANSACTIONS",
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
    ]
)
data class ScheduledTransaction(
    @PrimaryKey(true) @ColumnInfo("ID") val id: Int = 0,
    @ColumnInfo("ACCOUNT_ID") val accountId: Int = 0,
    @ColumnInfo("CATEGORY_ID") val categoryId: Int? = null,
    @ColumnInfo("TARGET_ACCOUNT_ID") val targetAccountId: Int? = null,
    @ColumnInfo("TYPE") val type: TransactionType = TransactionType.EXPENSE,
    @ColumnInfo("SOURCE_AMOUNT") val sourceAmount: Double = 0.0,
    @ColumnInfo("SOURCE_CURRENCY") @Serializable(CurrencyAsStringSerializer::class) val sourceCurrency: Currency = DEFAULT_CURRENCY,
    @ColumnInfo("TARGET_AMOUNT") val targetAmount: Double? = null,
    @ColumnInfo("TARGET_CURRENCY") @Serializable(CurrencyAsStringSerializer::class) val targetCurrency: Currency = DEFAULT_CURRENCY,
    @ColumnInfo("FX_RATE") val fxRate: Double? = null,
    @ColumnInfo("COMMENT") val comment: String = "",
    @ColumnInfo("PLANNED_NEXT_DATE") val plannedNextDate: LocalDate = LocalDate.now(),
    @ColumnInfo("REAL_NEXT_DATE") val realNextDate: LocalDate = plannedNextDate,
    @ColumnInfo("INTERVAL") val interval: Int = 1,
    @ColumnInfo("INTERVAL_TYPE") val intervalType: IntervalType = IntervalType.MONTH,
    @ColumnInfo("HOLIDAY_STRATEGY") val holidayStrategy: HolidayStrategy = HolidayStrategy.SAME_DAY,
    @ColumnInfo("COUNT") val count: Int = 0,
    @ColumnInfo("PLANNED_DAY_OF_MONTH") val plannedDayOfMonth: Int? = null,
)
