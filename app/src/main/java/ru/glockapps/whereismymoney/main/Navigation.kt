package ru.glockapps.whereismymoney.main

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import ru.glockapps.whereismymoney.screens.accounts.AccountsScreen
import ru.glockapps.whereismymoney.screens.accounts.child.addedit.AddEditAccountScreen
import ru.glockapps.whereismymoney.screens.accounts.child.group.AccountGroupsScreen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Navigation(navController: NavHostController) {
    NavHost(navController = navController, startDestination = RoutingNames.AccountsScreen) {
        composable<RoutingNames.AccountsScreen> {
            AccountsScreen(navController)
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
    }
}
