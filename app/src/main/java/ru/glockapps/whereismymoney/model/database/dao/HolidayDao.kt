package ru.glockapps.whereismymoney.model.database.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import ru.glockapps.whereismymoney.model.database.entities.Holiday

@Dao
interface HolidayDao {
    @Query("SELECT * FROM HOLIDAY_CALENDAR ORDER BY DATE, COUNTRY_CODE")
    fun selectHolidays(): Flow<List<Holiday>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(holiday: Holiday): Long

    @Delete
    suspend fun delete(holiday: Holiday)
}
