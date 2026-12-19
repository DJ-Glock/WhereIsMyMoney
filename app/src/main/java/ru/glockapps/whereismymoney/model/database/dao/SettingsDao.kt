package ru.glockapps.whereismymoney.model.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import ru.glockapps.whereismymoney.model.database.entities.Settings
import ru.glockapps.whereismymoney.model.enums.settings.MainScreen
import ru.glockapps.whereismymoney.model.enums.settings.ScheduledViewMode

@Dao
interface SettingsDao {
    @Query("SELECT * FROM SETTINGS WHERE ID = 1")
    fun selectSettings(): Flow<Settings>

    @Query("SELECT * FROM SETTINGS WHERE ID = 1")
    suspend fun selectSettingsOnce(): Settings

    @Update
    suspend fun update(settings: Settings)

    @Query("UPDATE SETTINGS SET MAIN_SCREEN = :mainScreen WHERE ID = 1")
    suspend fun updateMainScreen(mainScreen: MainScreen)

    @Query("UPDATE SETTINGS SET SCHEDULED_VIEW_MODE = :viewMode WHERE ID = 1")
    suspend fun updateScheduledViewMode(viewMode: ScheduledViewMode)

    @Query("UPDATE SETTINGS SET HIDE_PAST_HOLIDAYS = :hide WHERE ID = 1")
    suspend fun updateHidePastHolidays(hide: Boolean)
}
