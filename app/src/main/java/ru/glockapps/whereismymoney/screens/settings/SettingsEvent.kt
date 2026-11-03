package ru.glockapps.whereismymoney.screens.settings

import android.content.Context
import de.raphaelebner.roomdatabasebackup.core.RoomBackup
import java.util.Currency

sealed interface SettingsEvent {
    data class SetDefaultCurrency(val currency: Currency) : SettingsEvent
    data class BackupDatabase(val roomBackup: RoomBackup, val appContext: Context) : SettingsEvent
    data class RestoreDatabase(val roomBackup: RoomBackup, val appContext: Context) : SettingsEvent
}
