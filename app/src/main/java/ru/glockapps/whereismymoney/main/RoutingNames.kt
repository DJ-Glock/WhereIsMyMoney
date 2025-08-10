package ru.glockapps.whereismymoney.main

import kotlinx.serialization.Serializable
import ru.glockapps.whereismymoney.model.database.entities.Account
import ru.glockapps.whereismymoney.model.database.entities.AccountGroup

sealed class RoutingNames {
    @Serializable
    object AccountsScreen : RoutingNames()

    @Serializable
    data object AddAccountScreen : RoutingNames()

    @Serializable
    data class EditAccountScreen(val accountId: Int) : RoutingNames()

    @Serializable
    object AccountGroupsScreen : RoutingNames()

    @Serializable
    data class AccountTransactionsScreen(val accountId: Int) : RoutingNames()
}
