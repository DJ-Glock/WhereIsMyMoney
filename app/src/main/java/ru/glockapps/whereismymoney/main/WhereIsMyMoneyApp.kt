package ru.glockapps.whereismymoney.main

import android.Manifest
import android.annotation.SuppressLint
import android.content.res.Resources
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import com.google.accompanist.permissions.shouldShowRationale
import kotlinx.coroutines.CoroutineScope
import ru.glockapps.whereismymoney.common.composable.PermissionDialog
import ru.glockapps.whereismymoney.common.composable.RationaleDialog
import ru.glockapps.whereismymoney.common.snackbar.SnackbarManager
import ru.glockapps.whereismymoney.common.theme.WhereIsMyMoneyTheme

@SuppressLint("UnusedMaterial3ScaffoldPaddingParameter")
@Composable
@ExperimentalMaterial3Api
fun WhereIsMyMoneyApp() {
    val navController = rememberNavController()

    WhereIsMyMoneyTheme {
        RequestNotificationPermissionDialog()
        Surface {
            val appState = rememberAppState(navController = navController)

            Scaffold(
                snackbarHost = {
                    SnackbarHost(
                        hostState = appState.snackbarHostState,
                        modifier = Modifier.padding(8.dp),
                        snackbar = { snackbarData ->
                            Snackbar(snackbarData, contentColor = MaterialTheme.colorScheme.onPrimary)
                        },
                    )
                },
//                bottomBar = {
//                    BottomAppBar({ })
//                },
                content = { paddingValues ->
                    Navigation(navController)
                }
            )
        }
    }
}

@Composable
fun rememberAppState(
    navController: NavHostController,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    snackbarManager: SnackbarManager = SnackbarManager,
    resources: Resources = resources(),
    coroutineScope: CoroutineScope = rememberCoroutineScope(),
) = remember(navController, snackbarManager, resources, coroutineScope) {
    WhereIsMyMoneyState(navController, snackbarHostState, snackbarManager, resources, coroutineScope)
}

@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun RequestNotificationPermissionDialog() {
    val permissionState = rememberPermissionState(permission = Manifest.permission.POST_NOTIFICATIONS)

    if (!permissionState.status.isGranted) {
        if (permissionState.status.shouldShowRationale) {
            RationaleDialog()
        } else {
            PermissionDialog { permissionState.launchPermissionRequest() }
        }
    }
}

@Composable
@ReadOnlyComposable
fun resources(): Resources {
    LocalConfiguration.current
    return LocalResources.current
}

@Composable
fun getPackageName(): String = LocalContext.current.applicationInfo.packageName

@SuppressLint("DiscouragedApi")
@Composable
fun getResourceId(name: String) = resources().getIdentifier(name, "drawable", getPackageName())
