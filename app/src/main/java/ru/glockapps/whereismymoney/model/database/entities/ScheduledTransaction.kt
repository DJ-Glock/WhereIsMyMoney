package ru.glockapps.whereismymoney.model.database.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable
import ru.glockapps.whereismymoney.common.ext.getNextWorkingDate
import ru.glockapps.whereismymoney.common.ext.getPreviousWorkingDate
import ru.glockapps.whereismymoney.common.models.currency.PriceFormatter.DEFAULT_CURRENCY
import ru.glockapps.whereismymoney.model.enums.transaction.HolidayStrategy
import ru.glockapps.whereismymoney.model.enums.transaction.IntervalType
import ru.glockapps.whereismymoney.model.enums.transaction.TransactionType
import ru.glockapps.whereismymoney.model.serializers.CurrencyAsStringSerializer
import java.math.BigDecimal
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
    ],
)
data class ScheduledTransaction(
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
    @ColumnInfo("COMMENT") val comment: String = "",
    @ColumnInfo("PLANNED_NEXT_DATE") val plannedNextDate: LocalDate = LocalDate.now(),
    @ColumnInfo("REAL_NEXT_DATE") val realNextDate: LocalDate = plannedNextDate,
    @ColumnInfo("INTERVAL") val interval: Int = 1,
    @ColumnInfo("INTERVAL_TYPE") val intervalType: IntervalType = IntervalType.MONTH,
    @ColumnInfo("HOLIDAY_STRATEGY") val holidayStrategy: HolidayStrategy = HolidayStrategy.SAME_DAY,
    @ColumnInfo("COUNT") val count: Int = 0,
    @ColumnInfo("PLANNED_DAY_OF_MONTH") val plannedDayOfMonth: Int? = null,
)

/** The count includes the current occurrence. Zero means the schedule has no end. */
internal val ScheduledTransaction.isLastOccurrence: Boolean
    get() = count == 1

fun ScheduledTransaction.effectiveDate(holidays: HolidayCalendar): LocalDate =
    holidayStrategy.effectiveDate(plannedNextDate, holidays)

internal fun HolidayStrategy.effectiveDate(planned: LocalDate, holidays: HolidayCalendar): LocalDate = when (this) {
    HolidayStrategy.SAME_DAY -> planned
    HolidayStrategy.PREVIOUS_WORKING_DAY -> planned.getPreviousWorkingDate(holidays)
    HolidayStrategy.NEXT_WORKING_DAY -> planned.getNextWorkingDate(holidays)
}

/** The same scheduled transaction moved to its next date */
fun ScheduledTransaction.nextOccurrence(holidays: HolidayCalendar = emptyMap()): ScheduledTransaction {
    val timeToAdd = interval.toLong()
    val plannedDay = plannedDayOfMonth ?: plannedNextDate.dayOfMonth
    val nextPlannedDate = when (intervalType) {
        IntervalType.DAY -> plannedNextDate.plusDays(timeToAdd)
        IntervalType.WEEK -> plannedNextDate.plusWeeks(timeToAdd)
        IntervalType.MONTH -> plannedNextDate.plusMonths(timeToAdd).withPlannedDay(plannedDay)
        IntervalType.YEAR -> plannedNextDate.plusYears(timeToAdd).withPlannedDay(plannedDay)
    }

    val next = copy(
        plannedNextDate = nextPlannedDate,
        count = if (count > 1) count - 1 else 0,
        plannedDayOfMonth = plannedDay,
    )
    return next.copy(realNextDate = next.effectiveDate(holidays))
}

/**
 * Effective dates never decrease for a fixed strategy, even if several dates move to the same day.
 * Stop on the first effective date after [until], or when the planned date stops advancing.
 */
fun ScheduledTransaction.occurrences(
    until: LocalDate,
    holidays: HolidayCalendar = emptyMap(),
): Sequence<ScheduledTransaction> = generateSequence(copy(realNextDate = effectiveDate(holidays))) { current ->
    if (current.isLastOccurrence) {
        null
    } else {
        current.nextOccurrence(holidays).takeIf { it.plannedNextDate > current.plannedNextDate }
    }
}.takeWhile { it.realNextDate <= until }

/** Same month, but the planned day; the last day when the month is shorter */
private fun LocalDate.withPlannedDay(day: Int): LocalDate = withDayOfMonth(minOf(day, lengthOfMonth()))
