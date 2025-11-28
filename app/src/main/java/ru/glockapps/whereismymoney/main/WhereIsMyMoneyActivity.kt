package ru.glockapps.whereismymoney.main

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.ExperimentalMaterial3Api
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
@ExperimentalMaterial3Api
class WhereIsMyMoneyActivity : ComponentActivity() {
    private var appViewModel: WhereIsMyMoneyViewModel? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            appViewModel = whereIsMyMoneyApp()
        }
    }

    override fun onStart() {
        super.onStart()

        appViewModel?.let { viewModel ->
            viewModel.launchCatching { viewModel.getLatestFxRates() }
        }
    }
}
