package ru.glockapps.whereismymoney.main

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.res.Resources
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import com.google.accompanist.permissions.shouldShowRationale
import de.raphaelebner.roomdatabasebackup.core.RoomBackup
import kotlinx.coroutines.CoroutineScope
import ru.glockapps.whereismymoney.common.composable.PermissionDialog
import ru.glockapps.whereismymoney.common.composable.RationaleDialog
import ru.glockapps.whereismymoney.common.snackbar.SnackbarManager
import ru.glockapps.whereismymoney.common.theme.Gold
import ru.glockapps.whereismymoney.common.theme.WhereIsMyMoneyTheme
import ru.glockapps.whereismymoney.model.enums.settings.MainScreen
import ru.glockapps.whereismymoney.R.drawable as AppIcon
import ru.glockapps.whereismymoney.R.string as AppText

private val tabs = listOf(
    RoutingNames.AccountsScreen,
    RoutingNames.TransactionsScreen,
    RoutingNames.ScheduledScreen,
    RoutingNames.StatisticsScreen,
    RoutingNames.SettingsScreen,
    RoutingNames.MenuAccountsScreen,
    RoutingNames.MenuCategoriesScreen,
    RoutingNames.HelpScreen,
    RoutingNames.CreditsScreen,
    RoutingNames.DraftsScreen,
)

/** Destinations opened from the "More" menu: the More button is shown as selected for them */
private val moreMenuTabs = setOf(
    RoutingNames.StatisticsScreen,
    RoutingNames.SettingsScreen,
    RoutingNames.MenuAccountsScreen,
    RoutingNames.MenuCategoriesScreen,
    RoutingNames.HelpScreen,
    RoutingNames.CreditsScreen,
)

private val TabSaver = Saver<RoutingNames, Int>(
    save = { tabs.indexOf(it) },
    restore = { tabs.getOrElse(it) { RoutingNames.AccountsScreen } },
)

/**
 * Detects long press without breaking the regular click of the element.
 * Events are observed in the Initial pass, before the element's own click handling,
 * and the rest of the gesture is consumed after a long press, so the click isn't fired too.
 */
private fun Modifier.onLongPress(onLongPress: () -> Unit): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        var released = false
        withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
            // Returns on release, or when the gesture is cancelled (moved away, consumed by scroll)
            waitForUpOrCancellation(PointerEventPass.Initial)
            released = true
        }
        if (released) return@awaitEachGesture

        onLongPress()
        do {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            event.changes.forEach { it.consume() }
        } while (event.changes.any { it.pressed })
    }
}

@SuppressLint("UnusedMaterial3ScaffoldPaddingParameter")
@Composable
@ExperimentalMaterial3Api
fun whereIsMyMoneyApp(
    roomBackup: RoomBackup,
    appContext: Context,
    viewModel: WhereIsMyMoneyViewModel = hiltViewModel(),
): WhereIsMyMoneyViewModel {
    val navController = rememberNavController()
    val appState = rememberAppState(navController = navController)
    // Saveable, so selected tab survives activity recreation (theme, font size changes etc.)
    var navigationState: RoutingNames by rememberSaveable(stateSaver = TabSaver) {
        mutableStateOf(RoutingNames.AccountsScreen)
    }

    LifecycleStartEffect(Unit) {
        viewModel.updateFxRates()
        onStopOrDispose { }
    }

    // First tab shows accounts or categories
    val mainScreen by viewModel.mainScreen.collectAsState()
    val haptic = LocalHapticFeedback.current

    // Switches the first tab accounts <-> categories (saved as default) and opens it
    val openOtherMainScreen = {
        viewModel.setMainScreen(
            when (mainScreen) {
                MainScreen.CATEGORIES -> MainScreen.ACCOUNTS
                else -> MainScreen.CATEGORIES
            },
        )
        navigationState = RoutingNames.AccountsScreen
        navController.navigateToTab(RoutingNames.AccountsScreen)
    }
    var moreMenuExpanded by remember { mutableStateOf(false) }

    // App can be resumed on another day, so date-dependent data has to be refreshed
    LifecycleResumeEffect(Unit) {
        viewModel.refreshDate()
        onPauseOrDispose { }
    }

    WhereIsMyMoneyTheme {
        RequestNotificationPermissionDialog()
        Surface {
            Scaffold(
                snackbarHost = {
                    SnackbarHost(
                        hostState = appState.snackbarHostState,
                        modifier = Modifier.padding(8.dp),
                        snackbar = { snackbarData ->
                            Snackbar(snackbarData, contentColor = colorScheme.onPrimary)
                        },
                    )
                },
                bottomBar = {
                    BottomAppBar(
                        actions = {
                            NavigationBarItem(
                                selected = navigationState == RoutingNames.AccountsScreen,
                                onClick = {
                                    navigationState = RoutingNames.AccountsScreen
                                    navController.navigateToTab(RoutingNames.AccountsScreen)
                                },
                                // Long press switches accounts <-> categories and opens the tab
                                modifier = Modifier.onLongPress {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    openOtherMainScreen()
                                },
                                icon = {
                                    Icon(
                                        painter = painterResource(
                                            when (mainScreen) {
                                                MainScreen.CATEGORIES -> AppIcon.ic_btn_categories
                                                else -> AppIcon.ic_btn_accounts
                                            },
                                        ),
                                        contentDescription = "",
                                        modifier = Modifier.size(32.dp),
                                        tint = colorScheme.primary,
                                    )
                                },
                                label = {
                                    Text(
                                        stringResource(
                                            when (mainScreen) {
                                                MainScreen.CATEGORIES -> AppText.categories
                                                else -> AppText.accounts
                                            },
                                        ),
                                    )
                                },
                            )

                            NavigationBarItem(
                                selected = navigationState == RoutingNames.TransactionsScreen,
                                onClick = {
                                    navigationState = RoutingNames.TransactionsScreen
                                    navController.navigateToTab(RoutingNames.TransactionsScreen)
                                },
                                icon = {
                                    Icon(
                                        painter = painterResource(AppIcon.ic_btn_transactions),
                                        contentDescription = "",
                                        modifier = Modifier.size(32.dp),
                                        tint = colorScheme.primary,
                                    )
                                },
                                label = {
                                    Text(stringResource(AppText.transactions))
                                },
                            )

                            NavigationBarItem(
                                selected = navigationState == RoutingNames.ScheduledScreen,
                                onClick = {
                                    navigationState = RoutingNames.ScheduledScreen
                                    navController.navigateToTab(RoutingNames.ScheduledScreen)
                                },
                                icon = {
                                    val tintColor =
                                        when (viewModel.scheduledTransactionsForTodayExist.collectAsState().value) {
                                            true -> Gold
                                            false -> colorScheme.primary
                                        }
                                    Icon(
                                        painter = painterResource(AppIcon.ic_btn_scheduled),
                                        contentDescription = "",
                                        modifier = Modifier.size(32.dp),
                                        tint = tintColor,
                                    )
                                },
                                label = {
                                    Text(stringResource(AppText.scheduled_transactions))
                                },
                            )

                            NavigationBarItem(
                                selected = navigationState == RoutingNames.DraftsScreen,
                                onClick = {
                                    navigationState = RoutingNames.DraftsScreen
                                    navController.navigateToTab(RoutingNames.DraftsScreen)
                                },
                                icon = {
                                    Icon(
                                        painter = painterResource(AppIcon.ic_btn_notifications),
                                        contentDescription = null,
                                        modifier = Modifier.size(32.dp),
                                        tint = colorScheme.primary,
                                    )
                                },
                                label = {
                                    Text(stringResource(AppText.drafts))
                                },
                            )

                            // "More": menu with the screens that don't fit the tab bar
                            NavigationBarItem(
                                selected = navigationState in moreMenuTabs,
                                onClick = { moreMenuExpanded = true },
                                label = {
                                    Text(stringResource(AppText.more))
                                },
                                icon = {
                                    Box {
                                        Icon(
                                            painter = painterResource(AppIcon.ic_btn_app_menu),
                                            contentDescription = "",
                                            modifier = Modifier.size(28.dp),
                                            tint = colorScheme.primary,
                                        )

                                        MoreMenu(
                                            expanded = moreMenuExpanded,
                                            mainScreen = mainScreen,
                                            onDismiss = { moreMenuExpanded = false },
                                            onOpen = { route ->
                                                moreMenuExpanded = false
                                                navigationState = route
                                                navController.navigateToTab(route)
                                            },
                                        )
                                    }
                                },
                            )
                        },
                    )
                },
                content = { paddingValues ->
                    Box(modifier = Modifier.padding(bottom = paddingValues.calculateBottomPadding())) {
                        Navigation(navController, roomBackup, appContext)
                    }
                },
            )
        }
    }

    return viewModel
}

/** "More" menu of the tab bar: screens that don't fit the tab bar */
@Composable
private fun MoreMenu(
    expanded: Boolean,
    mainScreen: MainScreen?,
    onDismiss: () -> Unit,
    onOpen: (RoutingNames) -> Unit,
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        // The one of accounts/categories that the first tab doesn't show now.
        // It is opened as a separate screen, so the first tab mode is not changed
        val showingCategories = mainScreen == MainScreen.CATEGORIES
        MoreMenuItem(
            title = if (showingCategories) AppText.accounts else AppText.categories,
            icon = if (showingCategories) AppIcon.ic_btn_accounts else AppIcon.ic_btn_categories,
            onClick = {
                onOpen(if (showingCategories) RoutingNames.MenuAccountsScreen else RoutingNames.MenuCategoriesScreen)
            },
        )
        MoreMenuItem(
            title = AppText.statistics,
            icon = AppIcon.ic_btn_statistics,
            onClick = { onOpen(RoutingNames.StatisticsScreen) },
        )
        MoreMenuItem(
            title = AppText.settings,
            icon = AppIcon.ic_btn_settings,
            onClick = { onOpen(RoutingNames.SettingsScreen) },
        )
        MoreMenuItem(
            title = AppText.help,
            icon = AppIcon.ic_btn_help,
            onClick = { onOpen(RoutingNames.HelpScreen) },
        )
        MoreMenuItem(
            title = AppText.credits,
            icon = AppIcon.ic_btn_credits,
            onClick = { onOpen(RoutingNames.CreditsScreen) },
        )
    }
}

@Composable
private fun MoreMenuItem(
    @StringRes title: Int,
    @DrawableRes icon: Int,
    onClick: () -> Unit,
) {
    DropdownMenuItem(
        text = { Text(stringResource(title)) },
        leadingIcon = {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = colorScheme.primary,
            )
        },
        onClick = onClick,
    )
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
    val notificationsPermissionState = rememberPermissionState(permission = Manifest.permission.POST_NOTIFICATIONS)
    if (!notificationsPermissionState.status.isGranted) {
        if (notificationsPermissionState.status.shouldShowRationale) {
            RationaleDialog()
        } else {
            PermissionDialog { notificationsPermissionState.launchPermissionRequest() }
        }
    }

    val internetPermissionState = rememberPermissionState(permission = Manifest.permission.INTERNET)
    if (!internetPermissionState.status.isGranted) {
        if (!internetPermissionState.status.shouldShowRationale) {
            RationaleDialog()
        } else {
            PermissionDialog { internetPermissionState.launchPermissionRequest() }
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
fun getResourceId(name: String): Int {
    val result = resources().getIdentifier(name, "drawable", getPackageName()).takeIf { it != 0 }
    result?.let { return it }
    return AppIcon.ic_not_found
}

@SuppressLint("DiscouragedApi")
@Composable
fun getStringResourceId(name: String): Int {
    val result = resources().getIdentifier(name, "string", getPackageName()).takeIf { it != 0 }
    result?.let { return it }
    return AppText.error
}
