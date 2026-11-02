package ru.glockapps.whereismymoney.main

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.ExperimentalMaterial3Api
import dagger.hilt.android.AndroidEntryPoint
import de.raphaelebner.roomdatabasebackup.core.RoomBackup
import ru.glockapps.whereismymoney.model.database.AppDatabase
import javax.inject.Inject

@AndroidEntryPoint
@ExperimentalMaterial3Api
class WhereIsMyMoneyActivity : ComponentActivity() {
    lateinit var roomBackup: RoomBackup

    // Same instance as the rest of the app uses: backup library closes it before copying files,
    // a separate instance would leave the app's connection (and its WAL journal) open
    @Inject
    lateinit var appDatabase: AppDatabase
    private var appViewModel: WhereIsMyMoneyViewModel? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        roomBackup = RoomBackup(this)
            .database(appDatabase)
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
