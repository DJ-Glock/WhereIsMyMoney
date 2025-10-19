package ru.glockapps.whereismymoney.model.database.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import ru.glockapps.whereismymoney.model.database.entities.AccountGroup

@Dao
interface AccountGroupDao {
    @Query("SELECT * FROM ACCOUNT_GROUP")
    fun selectAccountGroups(): Flow<List<AccountGroup>>

    @Query("SELECT * FROM ACCOUNT_GROUP")
    suspend fun selectAccountGroupsOnce(): List<AccountGroup>

    @Query(
        "SELECT * FROM ACCOUNT_GROUP WHERE ID IN " +
            "(SELECT GROUP_ID FROM ACCOUNT WHERE CLOSE_TIME IS NULL)",
    )
    fun selectGroupsInUse(): Flow<List<AccountGroup>>

    @Query("SELECT * FROM ACCOUNT_GROUP WHERE ID = :id")
    suspend fun selectGroupByIdOnce(id: Int): AccountGroup

    @Upsert
    suspend fun upsert(group: AccountGroup)

    @Update
    suspend fun update(group: AccountGroup)

    @Update
    suspend fun update(groups: List<AccountGroup>)

    @Delete
    suspend fun delete(group: AccountGroup)

    @Query("INSERT OR REPLACE INTO ACCOUNT_GROUP VALUES(0,'',0, 0)")
    fun insertDefaultValue()
}
