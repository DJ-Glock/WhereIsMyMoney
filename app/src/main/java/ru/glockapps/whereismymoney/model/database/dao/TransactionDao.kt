package ru.glockapps.whereismymoney.model.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Update
import ru.glockapps.whereismymoney.model.database.entities.Transaction

@Dao
interface TransactionDao {
    @Insert
    suspend fun insert(transaction: Transaction)

    @Update
    suspend fun update(transaction: Transaction)
}
