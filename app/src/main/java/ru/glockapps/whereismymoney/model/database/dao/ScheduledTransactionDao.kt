package ru.glockapps.whereismymoney.model.database.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.MapColumn
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import ru.glockapps.whereismymoney.model.database.AppDatabase
import ru.glockapps.whereismymoney.model.database.entities.Holiday
import ru.glockapps.whereismymoney.model.database.entities.HolidayCalendar
import ru.glockapps.whereismymoney.model.database.entities.ScheduledTransaction
import ru.glockapps.whereismymoney.model.database.entities.effectiveDate
import ru.glockapps.whereismymoney.model.enums.transaction.HolidayStrategy
import java.time.LocalDate

data class DueCandidate(
    val countryCode: String?,
    val strategy: HolidayStrategy,
    val plannedDate: LocalDate,
)

data class Schedule(
    val transactions: List<ScheduledTransaction> = emptyList(),
    val holidaysByAccount: Map<Int, HolidayCalendar> = emptyMap(),
)

@Dao
abstract class ScheduledTransactionDao(private val database: AppDatabase) {
    @Query("SELECT * FROM SCHEDULED_TRANSACTIONS")
    abstract suspend fun selectAllTransactionsOnce(): List<ScheduledTransaction>

    @Query("SELECT * FROM SCHEDULED_TRANSACTIONS WHERE id = :id")
    abstract fun selectTransactionById(id: Int): Flow<ScheduledTransaction>

    @Query("SELECT * FROM SCHEDULED_TRANSACTIONS WHERE id = :id")
    abstract suspend fun selectTransactionByIdOnce(id: Int): ScheduledTransaction

    @Query("""
        SELECT A.ID, A.COUNTRY_CODE FROM ACCOUNT A
        WHERE A.COUNTRY_CODE IS NOT NULL AND EXISTS (
            SELECT 1 FROM SCHEDULED_TRANSACTIONS S
            WHERE S.ACCOUNT_ID = A.ID AND S.HOLIDAY_STRATEGY != 'SAME_DAY'
        )
    """)
    protected abstract suspend fun selectSourceCountries():
        Map<@MapColumn(columnName = "ID") Int, @MapColumn(columnName = "COUNTRY_CODE") String>

    @Query("""
        SELECT * FROM HOLIDAY_CALENDAR
        WHERE COUNTRY_CODE IN (:codes) AND DATE BETWEEN :start AND :end
    """)
    protected abstract suspend fun selectHolidays(
        codes: Set<String>,
        start: LocalDate,
        end: LocalDate,
    ): List<Holiday>

    private suspend fun calendars(
        codes: Set<String>,
        start: LocalDate = LocalDate.MIN,
        end: LocalDate = LocalDate.MAX,
    ): Map<String, HolidayCalendar> {
        if (codes.isEmpty()) return emptyMap()
        return selectHolidays(codes, start, end).groupBy { it.countryCode }.mapValues { (_, entries) ->
            entries.associate { it.date to it.isHoliday }
        }
    }

    // Only the invalidation is observed. All inputs for each emission come from one database snapshot.
    private fun <K : Any, T : Any> observeSnapshot(
        selectInputs: suspend () -> K,
        load: suspend (K) -> T,
    ): Flow<T> = flow {
        var previous: K? = null
        database.invalidationTracker.createFlow("SCHEDULED_TRANSACTIONS", "ACCOUNT", "HOLIDAY_CALENDAR")
            .collect { changed ->
                val result = database.withTransaction {
                    val inputs = selectInputs()
                    // Balance changes invalidate ACCOUNT too. Skip the expensive reads if countries did not change.
                    if (changed.singleOrNull().equals("ACCOUNT", ignoreCase = true) && inputs == previous) {
                        return@withTransaction null
                    }
                    previous = inputs
                    load(inputs)
                }
                if (result != null) emit(result)
            }
    }.distinctUntilChanged()

    fun observeSchedule(): Flow<Schedule> = observeSnapshot(::selectSourceCountries) { countries ->
        val byCountry = calendars(countries.values.toSet())
        val byAccount = countries.mapValues { (_, code) -> byCountry[code].orEmpty() }
        val adjusted = selectAllTransactionsOnce().map { transaction ->
            val date = transaction.effectiveDate(byAccount[transaction.accountId].orEmpty())
            transaction.copy(realNextDate = date)
        }
        Schedule(adjusted, byAccount)
    }

    // For a fixed country and strategy, later planned dates cannot have earlier effective dates.
    @Query("""
        SELECT A.COUNTRY_CODE AS countryCode, S.HOLIDAY_STRATEGY AS strategy,
               MIN(S.PLANNED_NEXT_DATE) AS plannedDate
        FROM SCHEDULED_TRANSACTIONS S
        LEFT JOIN ACCOUNT A ON A.ID = S.ACCOUNT_ID AND S.HOLIDAY_STRATEGY != 'SAME_DAY'
        WHERE S.PLANNED_NEXT_DATE <= :date OR S.HOLIDAY_STRATEGY = 'PREVIOUS_WORKING_DAY'
        GROUP BY A.COUNTRY_CODE, S.HOLIDAY_STRATEGY
        ORDER BY A.COUNTRY_CODE, S.HOLIDAY_STRATEGY
    """)
    protected abstract suspend fun selectDueCandidates(date: LocalDate): List<DueCandidate>

    fun scheduledTransactionsDueByDateExist(date: LocalDate): Flow<Boolean> =
        observeSnapshot({ selectDueCandidates(date) }) { candidates ->
            if (candidates.isEmpty()) return@observeSnapshot false
            if (candidates.any { it.plannedDate <= date && it.strategy != HolidayStrategy.NEXT_WORKING_DAY }) {
                return@observeSnapshot true
            }

            // Once a shift crosses the cutoff, any holidays beyond it cannot change the answer.
            val byCountry = calendars(
                codes = candidates.mapNotNull { it.countryCode }.toSet(),
                start = minOf(date, candidates.minOf { it.plannedDate }),
                end = maxOf(date, candidates.maxOf { it.plannedDate }),
            )
            candidates.any { it.strategy.effectiveDate(it.plannedDate, byCountry[it.countryCode].orEmpty()) <= date }
        }

    // Transfers use the source account. NULL country matches no holidays.
    @Query("""
        SELECT * FROM HOLIDAY_CALENDAR
        WHERE COUNTRY_CODE = (SELECT COUNTRY_CODE FROM ACCOUNT WHERE ID = :accountId)
    """)
    protected abstract suspend fun selectHolidaysForAccount(accountId: Int): List<Holiday>

    suspend fun holidayCalendar(accountId: Int): HolidayCalendar =
        selectHolidaysForAccount(accountId).associate { it.date to it.isHoliday }

    @Transaction
    open suspend fun save(transaction: ScheduledTransaction) {
        val holidays = when (transaction.holidayStrategy) {
            HolidayStrategy.SAME_DAY -> emptyMap()
            else -> holidayCalendar(transaction.accountId)
        }
        val adjusted = transaction.copy(realNextDate = transaction.effectiveDate(holidays))
        if (transaction.id == 0) insert(adjusted) else update(adjusted)
    }

    @Insert
    abstract suspend fun insert(transaction: ScheduledTransaction)

    @Update
    abstract suspend fun update(transaction: ScheduledTransaction)

    @Delete
    abstract suspend fun delete(transaction: ScheduledTransaction)
}
