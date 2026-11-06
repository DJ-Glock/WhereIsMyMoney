package ru.glockapps.whereismymoney.model.database.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import ru.glockapps.whereismymoney.model.database.entities.FxRate
import java.time.LocalDate

@Dao
interface FxRateDao {
    @Query(
        """
        SELECT R.* FROM FX_RATE R
        INNER JOIN (
            SELECT BASE_CCY, TARGET_CCY, MAX(DATE) AS DATE FROM FX_RATE GROUP BY BASE_CCY, TARGET_CCY
        ) L ON R.BASE_CCY = L.BASE_CCY AND R.TARGET_CCY = L.TARGET_CCY AND R.DATE = L.DATE
    """
    )
    fun getLatestFxRates(): Flow<List<FxRate>>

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
