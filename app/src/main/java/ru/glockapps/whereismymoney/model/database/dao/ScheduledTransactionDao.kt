package ru.glockapps.whereismymoney.model.database.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import ru.glockapps.whereismymoney.model.database.entities.ScheduledTransaction
import java.time.LocalDate

@Dao
interface ScheduledTransactionDao {
    @Query("SELECT * FROM SCHEDULED_TRANSACTIONS")
    fun selectAllTransactions(): Flow<List<ScheduledTransaction>>

    @Query("SELECT * FROM SCHEDULED_TRANSACTIONS WHERE id = :id")
    fun selectTransactionById(id: Int): Flow<ScheduledTransaction>

    @Query("SELECT * FROM SCHEDULED_TRANSACTIONS WHERE id = :id")
    suspend fun selectTransactionByIdOnce(id: Int): ScheduledTransaction

    @Query("SELECT COUNT(*) > 0 AS EXIST FROM SCHEDULED_TRANSACTIONS " +
        "WHERE REAL_NEXT_DATE = unixepoch(date('now','start of day'))/(24*60*60)")
    fun scheduledTransactionsForTodayExist(): Flow<Boolean>

    @Insert
    suspend fun insert(transaction: ScheduledTransaction)

    @Update
    suspend fun update(transaction: ScheduledTransaction)

    @Delete
    suspend fun delete(transaction: ScheduledTransaction)
}
