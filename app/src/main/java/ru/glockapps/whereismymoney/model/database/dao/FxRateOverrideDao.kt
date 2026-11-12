package ru.glockapps.whereismymoney.model.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import ru.glockapps.whereismymoney.model.database.entities.FxRateOverride
import java.util.Currency

@Dao
interface FxRateOverrideDao {
    @Query("SELECT * FROM FX_RATE_OVERRIDE ORDER BY BASE_CCY, TARGET_CCY")
    fun selectAll(): Flow<List<FxRateOverride>>

    @Query("SELECT * FROM FX_RATE_OVERRIDE ORDER BY BASE_CCY, TARGET_CCY")
    suspend fun selectAllOnce(): List<FxRateOverride>

    @Query("SELECT * FROM FX_RATE_OVERRIDE WHERE ID = :id")
    suspend fun selectByIdOnce(id: Int): FxRateOverride?

    @Query("SELECT EXISTS(SELECT 1 FROM FX_RATE_OVERRIDE WHERE BASE_CCY = :baseCcy AND TARGET_CCY = :targetCcy)")
    suspend fun exists(baseCcy: Currency, targetCcy: Currency): Boolean

    @Insert
    suspend fun insert(overrides: List<FxRateOverride>)

    /** Removes the rate of the pair together with its inverse rate */
    @Query(
        """
        DELETE FROM FX_RATE_OVERRIDE
        WHERE (BASE_CCY = :first AND TARGET_CCY = :second) OR (BASE_CCY = :second AND TARGET_CCY = :first)
    """
    )
    suspend fun deletePair(first: Currency, second: Currency)
}
