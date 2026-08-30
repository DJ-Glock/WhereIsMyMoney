package ru.glockapps.whereismymoney.main

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.ExperimentalMaterial3Api
import dagger.hilt.android.AndroidEntryPoint
import de.raphaelebner.roomdatabasebackup.core.RoomBackup
import ru.glockapps.whereismymoney.model.services.modules.DatabaseService

@AndroidEntryPoint
@ExperimentalMaterial3Api
class WhereIsMyMoneyActivity : ComponentActivity() {
    lateinit var roomBackup: RoomBackup
    private var appViewModel: WhereIsMyMoneyViewModel? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        roomBackup = RoomBackup(this)
            .database(DatabaseService.provideDatabase(this))
            .enableLogDebug(true)
            .backupIsEncrypted(false)
            .backupLocation(RoomBackup.BACKUP_FILE_LOCATION_CUSTOM_DIALOG)
            .maxFileCount(5)

        setContent {
            appViewModel = whereIsMyMoneyApp(roomBackup, applicationContext)
        }
    }

    override fun onStart() {
        super.onStart()

        appViewModel?.let { viewModel ->
            viewModel.launchCatching {
                viewModel.getLatestFxRates()
                viewModel.removeOldFxRates()
            }
        }
    }
}
