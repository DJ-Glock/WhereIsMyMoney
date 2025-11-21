package ru.glockapps.whereismymoney.model.database.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import ru.glockapps.whereismymoney.model.database.entities.Transaction

@Dao
interface TransactionDao {
    @Query("SELECT * FROM TRANSACTIONS")
    fun selectAllTransactions(): Flow<List<Transaction>>

    @Query("SELECT * FROM TRANSACTIONS WHERE (ACCOUNT_ID = :accountId OR TARGET_ACCOUNT_ID = :accountId)")
    fun selectAccountTransactions(accountId: Int): Flow<List<Transaction>>

    @Query(
        """
        SELECT * FROM TRANSACTIONS WHERE CATEGORY_ID IN (
            SELECT ID FROM CATEGORY WHERE PARENT_CATEGORY_ID = :categoryId
            UNION
            SELECT :categoryId
        )
    """
    )
    fun selectCategoryTransactions(categoryId: Int): Flow<List<Transaction>>

    @Query("SELECT * FROM TRANSACTIONS WHERE id = :id")
    fun selectTransactionById(id: Int): Flow<Transaction>

    @Query("SELECT * FROM TRANSACTIONS WHERE id = :id")
    suspend fun selectTransactionByIdOnce(id: Int): Transaction

    @Insert
    suspend fun insert(transaction: Transaction)

    @Update
    suspend fun update(transaction: Transaction)

    @Delete
    suspend fun delete(transaction: Transaction)
}
