package ru.glockapps.whereismymoney.main

import android.content.Context
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.animation.Crossfade
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavController
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import de.raphaelebner.roomdatabasebackup.core.RoomBackup
import ru.glockapps.whereismymoney.model.enums.settings.MainScreen
import ru.glockapps.whereismymoney.screens.accounts.view.AccountsScreen
import ru.glockapps.whereismymoney.screens.accounts.addedit.AddEditAccountScreen
import ru.glockapps.whereismymoney.screens.accounts.group.AccountGroupsScreen
import ru.glockapps.whereismymoney.screens.categories.CategoriesScreen
import ru.glockapps.whereismymoney.screens.categories.child.AddEditCategoryScreen
import ru.glockapps.whereismymoney.screens.documentation.CreditsScreen
import ru.glockapps.whereismymoney.screens.documentation.HelpScreen
import ru.glockapps.whereismymoney.screens.drafts.DraftsScreen
import ru.glockapps.whereismymoney.screens.scheduled.ScheduledScreen
import ru.glockapps.whereismymoney.screens.settings.FxRatesScreen
import ru.glockapps.whereismymoney.screens.settings.SettingsScreen
import ru.glockapps.whereismymoney.screens.settings.holidays.HolidayCalendarScreen
import ru.glockapps.whereismymoney.screens.settings.notifications.NotificationImportScreen
import ru.glockapps.whereismymoney.screens.statistics.StatisticsScreen
import ru.glockapps.whereismymoney.screens.transactions.addedit.AddTransactionScreen
import ru.glockapps.whereismymoney.screens.transactions.view.TransactionsScreen
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Navigation(navController: NavHostController, roomBackup: RoomBackup, appContext: Context) {
    NavHost(
        navController = navController,
        startDestination = RoutingNames.AccountsScreen,
        enterTransition = { appEnterTransition() },
        exitTransition = { appExitTransition() },
        popEnterTransition = { appPopEnterTransition() },
        popExitTransition = { appPopExitTransition() },
    ) {
        composable<RoutingNames.AccountsScreen> {
            AccountsAndCategoriesScreen(navController)
        }

        composable<RoutingNames.AddAccountScreen> {
            AddEditAccountScreen(navController)
        }

        composable<RoutingNames.EditAccountScreen> {
            val args = it.toRoute<RoutingNames.EditAccountScreen>()
            AddEditAccountScreen(navController, editedAccountData = args)
        }

        composable<RoutingNames.AccountGroupsScreen> {
            AccountGroupsScreen(navController)
        }

        composable<RoutingNames.AddCategoryScreen> {
            val args = it.toRoute<RoutingNames.AddCategoryScreen>()
            AddEditCategoryScreen(navController, args.categoryType, position = args.position)
        }

        composable<RoutingNames.AddChildCategoryScreen> {
            val args = it.toRoute<RoutingNames.AddChildCategoryScreen>()
            AddEditCategoryScreen(
                navController,
                args.categoryType,
                parentCategoryId = args.parentCategoryId,
                position = args.position,
            )
        }

        composable<RoutingNames.EditCategoryScreen> {
            val args = it.toRoute<RoutingNames.EditCategoryScreen>()
            AddEditCategoryScreen(navController, args.categoryType, editedCategoryId = args.categoryId)
        }

        composable<RoutingNames.EditChildCategoryScreen> {
            val args = it.toRoute<RoutingNames.EditChildCategoryScreen>()
            AddEditCategoryScreen(
                navController,
                args.categoryType,
                editedCategoryId = args.categoryId,
                args.parentCategoryId,
            )
        }

        composable<RoutingNames.AddTransactionForCategoryScreen> {
            val args = it.toRoute<RoutingNames.AddTransactionForCategoryScreen>()
            AddTransactionScreen(navController, categoryId = args.categoryId, transactionType = args.transType)
        }

        composable<RoutingNames.AddTransactionForAccountScreen> {
            val args = it.toRoute<RoutingNames.AddTransactionForAccountScreen>()
            AddTransactionScreen(navController, accountId = args.accountId, transactionType = args.transactionType)
        }

        composable<RoutingNames.EditTransaction> {
            val args = it.toRoute<RoutingNames.EditTransaction>()
            AddTransactionScreen(navController, editedTransactionId = args.transactionId)
        }

        composable<RoutingNames.EditScheduledTransaction> {
            val args = it.toRoute<RoutingNames.EditScheduledTransaction>()
            AddTransactionScreen(navController, editedScheduledTransactionId = args.scheduledTransactionId)
        }

        composable<RoutingNames.RefundTransaction> {
            val args = it.toRoute<RoutingNames.RefundTransaction>()
            AddTransactionScreen(navController, refundedTransactionId = args.expenseTransactionId)
        }

        composable<RoutingNames.AccountTransactionsScreen> {
            val args = it.toRoute<RoutingNames.AccountTransactionsScreen>()
            TransactionsScreen(navController, accountId = args.accountId)
        }

        composable<RoutingNames.CategoryTransactionsScreen> {
            val args = it.toRoute<RoutingNames.CategoryTransactionsScreen>()
            TransactionsScreen(navController, categoryId = args.categoryId, accountIds = args.accountIds.toSet())
        }

        composable<RoutingNames.CategoryPeriodTransactionsScreen> {
            val args = it.toRoute<RoutingNames.CategoryPeriodTransactionsScreen>()
            TransactionsScreen(
                navController,
                categoryId = args.categoryId,
                dateFrom = LocalDate.ofEpochDay(args.dateFromEpochDay),
                dateTo = LocalDate.ofEpochDay(args.dateToEpochDay),
                accountIds = args.accountIds.toSet(),
                showSubcategoryChart = args.showSubcategoryChart,
            )
        }

        composable<RoutingNames.TransactionsScreen> {
            TransactionsScreen(navController)
        }

        composable<RoutingNames.ScheduledScreen> {
            ScheduledScreen(navController)
        }

        composable<RoutingNames.StatisticsScreen> {
            StatisticsScreen(navController)
        }

        composable<RoutingNames.SettingsScreen> {
            SettingsScreen(
                roomBackup = roomBackup,
                appContext = appContext,
                onFxRates = { navController.navigateOnce(RoutingNames.FxRatesScreen) },
                onHolidayCalendar = { navController.navigateOnce(RoutingNames.HolidayCalendarScreen) },
                onNotificationImport = { navController.navigateOnce(RoutingNames.NotificationImportScreen) },
            )
        }

        composable<RoutingNames.FxRatesScreen> {
            FxRatesScreen()
        }

        composable<RoutingNames.NotificationImportScreen> {
            NotificationImportScreen()
        }

        composable<RoutingNames.DraftsScreen> {
            DraftsScreen(onReview = { navController.navigateOnce(RoutingNames.ReviewBankDraft(it)) })
        }

        composable<RoutingNames.ReviewBankDraft> {
            val args = it.toRoute<RoutingNames.ReviewBankDraft>()
            AddTransactionScreen(navController, bankDraftId = args.id)
        }

        composable<RoutingNames.HelpScreen> {
            HelpScreen()
        }

        composable<RoutingNames.CreditsScreen> {
            CreditsScreen()
        }

        composable<RoutingNames.HolidayCalendarScreen> {
            HolidayCalendarScreen()
        }

        composable<RoutingNames.MenuAccountsScreen> {
            AccountsScreen(navController)
        }

        composable<RoutingNames.MenuCategoriesScreen> {
            CategoriesScreen(navController)
        }
    }
}

/** First tab: shows accounts or categories, depending on the mode stored in settings */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AccountsAndCategoriesScreen(
    navController: NavHostController,
    viewModel: WhereIsMyMoneyViewModel = hiltViewModel(),
) {
    // null until settings are loaded, so the default screen doesn't flash on start
    val mainScreen by viewModel.mainScreen.collectAsState()

    Crossfade(targetState = mainScreen, label = "mainScreen") { screen ->
        when (screen) {
            MainScreen.ACCOUNTS -> AccountsScreen(navController)

            MainScreen.CATEGORIES -> CategoriesScreen(navController)

            null -> Unit
        }
    }
}

/**
 * Current screen is fully shown and not leaving. While a transition runs, the destination isn't resumed yet,
 * so requests coming from a quick double tap are ignored instead of opening/closing a screen twice.
 */
private fun NavController.isCurrentScreenResumed(): Boolean =
    currentBackStackEntry?.lifecycle?.currentState == Lifecycle.State.RESUMED

/** [NavController.navigate] protected against double taps, see [isCurrentScreenResumed] */
fun NavController.navigateOnce(route: RoutingNames) {
    if (isCurrentScreenResumed()) navigate(route)
}

/** [NavController.navigateUp] protected against double taps, see [isCurrentScreenResumed] */
fun NavController.navigateUpOnce(): Boolean = isCurrentScreenResumed() && navigateUp()

/**
 * Switches bottom-bar tab. The screen being left is popped (as before), but when it is a tab
 * its state (ViewModel, scroll position, etc.) is saved and restored when user comes back.
 * So switching tabs doesn't rebuild the screen from scratch and content doesn't "pop in"
 * after the transition animation.
 */
fun NavHostController.navigateToTab(route: RoutingNames) {
    val current = currentDestination
    if (current?.hasRoute(route::class) == true) return

    navigate(route) {
        current?.let { destination ->
            popUpTo(destination.id) {
                inclusive = true
                saveState = destination.isTab()
            }
        }
        launchSingleTop = true
        restoreState = true
    }
}
