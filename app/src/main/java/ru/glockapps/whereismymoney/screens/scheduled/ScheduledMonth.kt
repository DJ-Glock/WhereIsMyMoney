package ru.glockapps.whereismymoney.screens.scheduled

import ru.glockapps.whereismymoney.model.database.entities.ScheduledTransaction
import ru.glockapps.whereismymoney.model.database.entities.occurrences
import java.time.LocalDate
import java.time.YearMonth

/** Scheduled incomes and expenses of a month for the calendar mode, amounts in the default currency */
data class ScheduledMonth(
    val month: YearMonth,
    /** Net amount (incomes minus expenses) of each day that has scheduled incomes or expenses */
    val dayTotals: Map<LocalDate, Double> = emptyMap(),
    val income: Double = 0.0,
    val expense: Double = 0.0,
    /** Current balance plus all scheduled balance changes up to the end of the month */
    val forecastBalance: Double = 0.0,
)

/**
 * Builds [ScheduledMonth] from the scheduled transactions and all their repetitions up to the end of [month].
 * Occurrences before the month (including overdue ones) are not shown in the month, but count in the forecast.
 * [signedAmount] gives the amount of an income (positive) or expense (negative) shown in the month,
 * null for occurrences that are not shown (e.g. transfers). [balanceChange] gives how an occurrence
 * changes the balance for the forecast.
 */
fun scheduledMonth(
    transactions: List<ScheduledTransaction>,
    month: YearMonth,
    balance: Double,
    signedAmount: (ScheduledTransaction) -> Double?,
    balanceChange: (ScheduledTransaction) -> Double,
): ScheduledMonth {
    val monthEnd = month.atEndOfMonth()
    // A weekend date can move to the previous working day, so occurrences planned right after the month are checked too
    val occurrences = transactions
        .flatMap { it.occurrences(until = monthEnd.plusDays(HOLIDAY_SHIFT_DAYS)) }
        .filter { it.realNextDate <= monthEnd }

    val ofMonth = occurrences
        .filter { YearMonth.from(it.realNextDate) == month }
        .mapNotNull { occurrence -> signedAmount(occurrence)?.let { occurrence.realNextDate to it } }

    return ScheduledMonth(
        month = month,
        dayTotals = ofMonth.groupBy({ it.first }, { it.second }).mapValues { (_, amounts) -> amounts.sum() },
        income = ofMonth.sumOf { (_, amount) -> if (amount > 0) amount else 0.0 },
        expense = ofMonth.sumOf { (_, amount) -> if (amount < 0) -amount else 0.0 },
        forecastBalance = balance + occurrences.sumOf(balanceChange),
    )
}

private const val HOLIDAY_SHIFT_DAYS = 2L
