package ru.glockapps.whereismymoney.model.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import ru.glockapps.whereismymoney.model.database.entities.Settings

@Dao
interface SettingsDao {
    @Query("SELECT * FROM SETTINGS WHERE ID = 1")
    fun selectSettings(): Flow<Settings>

    @Query("SELECT * FROM SETTINGS WHERE ID = 1")
    suspend fun selectSettingsOnce(): Settings

    @Update
    suspend fun update(settings: Settings)

    @Query("INSERT OR IGNORE INTO SETTINGS VALUES(1,0,'EUR')")
    fun insertDefaultValue()
}
