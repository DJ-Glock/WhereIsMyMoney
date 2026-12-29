package ru.glockapps.whereismymoney.screens.settings

import android.content.Context
import android.net.Uri
import de.raphaelebner.roomdatabasebackup.core.RoomBackup
import ru.glockapps.whereismymoney.model.database.entities.FxRateOverride
import java.util.Currency

sealed interface SettingsEvent {
    data class SetDefaultCurrency(val currency: Currency) : SettingsEvent
    data class BackupDatabase(val roomBackup: RoomBackup, val appContext: Context) : SettingsEvent
    data class RestoreDatabase(val uri: Uri, val appContext: Context) : SettingsEvent

    data class SetLoadFxRates(val enabled: Boolean) : SettingsEvent
    data object AddFxRateOverride : SettingsEvent
    data class EditFxRateOverride(val override: FxRateOverride, val rateOnly: Boolean = false) : SettingsEvent
    data class SetFxRateOverrideBase(val currency: Currency) : SettingsEvent
    data class SetFxRateOverrideTarget(val currency: Currency) : SettingsEvent
    data class SetFxRateOverrideRate(val rate: String) : SettingsEvent
    data object SaveFxRateOverride : SettingsEvent
    data object CancelFxRateOverride : SettingsEvent
    data class DeleteFxRateOverride(val override: FxRateOverride) : SettingsEvent
}
