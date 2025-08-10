package ru.glockapps.whereismymoney.main

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.navigation.compose.rememberNavController
import dagger.hilt.android.AndroidEntryPoint
import ru.glockapps.whereismymoney.common.theme.WhereIsMyMoneyTheme

@AndroidEntryPoint
@ExperimentalMaterial3Api
class WhereIsMyMoneyActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            WhereIsMyMoneyApp()
        }
    }
}
