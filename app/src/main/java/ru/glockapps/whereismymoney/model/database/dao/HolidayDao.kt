package ru.glockapps.whereismymoney.model.database.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import ru.glockapps.whereismymoney.model.database.entities.Holiday
import java.time.LocalDate

@Dao
interface HolidayDao {
    @Query("SELECT * FROM HOLIDAY_CALENDAR WHERE DATE >= :fromDate ORDER BY DATE, COUNTRY_CODE")
    fun selectHolidays(fromDate: LocalDate = LocalDate.MIN): Flow<List<Holiday>>

    @Query("SELECT DISTINCT COUNTRY_CODE FROM HOLIDAY_CALENDAR")
    fun selectCountryCodes(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(holiday: Holiday): Long

    @Query("""
        SELECT DATE FROM HOLIDAY_CALENDAR
        WHERE COUNTRY_CODE = :countryCode AND DATE IN (:dates) AND IS_HOLIDAY = 1
    """)
    suspend fun existingHolidays(countryCode: String, dates: List<LocalDate>): List<LocalDate>

    @Upsert
    suspend fun upsert(holidays: List<Holiday>)

    @Transaction
    suspend fun importHolidays(countryCode: String, dates: List<LocalDate>) {
        if (dates.isEmpty()) return
        val existing = existingHolidays(countryCode, dates).toSet()
        val changes = dates.filterNot { it in existing }.map { Holiday(countryCode, it, isHoliday = true) }
        if (changes.isNotEmpty()) upsert(changes)
    }

    @Delete
    suspend fun delete(holiday: Holiday)
}
