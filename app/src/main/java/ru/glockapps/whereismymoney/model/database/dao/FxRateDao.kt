package ru.glockapps.whereismymoney.model.database.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import ru.glockapps.whereismymoney.model.database.entities.FxRate
import java.time.LocalDate
import java.util.Currency

@Dao
interface FxRateDao {
    /** Manual rates from FX_RATE_OVERRIDE replace the downloaded ones of the same currency pair */
    /* 2440587.5 is the number of days between the Julian epoch and the Unix epoch. */
    @Query(
        """
        SELECT -O.ID AS ID, CAST(julianday('now') - 2440587.5 AS INTEGER) AS DATE, O.BASE_CCY, O.TARGET_CCY, O.RATE
        FROM FX_RATE_OVERRIDE O
        UNION ALL
        SELECT R.ID, R.DATE, R.BASE_CCY, R.TARGET_CCY, R.RATE FROM FX_RATE R
        INNER JOIN (
            SELECT BASE_CCY, TARGET_CCY, MAX(DATE) AS DATE FROM FX_RATE GROUP BY BASE_CCY, TARGET_CCY
        ) L ON R.BASE_CCY = L.BASE_CCY AND R.TARGET_CCY = L.TARGET_CCY AND R.DATE = L.DATE
        WHERE NOT EXISTS (
            SELECT 1 FROM FX_RATE_OVERRIDE O WHERE O.BASE_CCY = R.BASE_CCY AND O.TARGET_CCY = R.TARGET_CCY
        )
    """,
    )
    fun getLatestFxRates(): Flow<List<FxRate>>

    @Query("SELECT EXISTS(SELECT 1 FROM FX_RATE WHERE DATE = :date AND BASE_CCY = :base)")
    suspend fun hasRates(date: LocalDate, base: Currency): Boolean

    @Query("DELETE FROM FX_RATE WHERE DATE = :date")
    suspend fun deleteForDate(date: LocalDate)

    @Query("SELECT * FROM FX_RATE WHERE DATE = :date")
    suspend fun getFxRatesForDate(date: LocalDate): List<FxRate>

    @Query("SELECT * FROM FX_RATE WHERE DATE < :date")
    suspend fun getFxRatesBeforeDate(date: LocalDate): List<FxRate>

    @Insert
    suspend fun insert(fxRate: FxRate)

    @Insert
    suspend fun insert(fxRates: List<FxRate>)

    @Delete
    suspend fun delete(fxRates: List<FxRate>)
}
