package ru.glockapps.whereismymoney.screens.scheduled

import ru.glockapps.whereismymoney.common.ext.getNextDateType
import ru.glockapps.whereismymoney.model.database.entities.Account
import ru.glockapps.whereismymoney.model.database.entities.Category
import ru.glockapps.whereismymoney.model.database.entities.ScheduledTransaction
import ru.glockapps.whereismymoney.model.enums.scheduled.NextDateType

data class ScheduledState(
    val transactions: List<ScheduledTransaction> = emptyList(),
    val accounts: List<Account> = emptyList(),
    val categories: List<Category> = emptyList(),

    val selectedTransaction: ScheduledTransaction? = null,
    val showingContextMenu: Boolean = false,
    val removingTransaction: Boolean = false
) {
    val transactionsGrouped: Map<NextDateType, List<ScheduledTransaction>>
        get() = transactions.sortedBy { it.realNextDate }.groupBy { it.realNextDate.getNextDateType() }

    fun getAccount(id: Int): Account =
        accounts.firstOrNull { it.id == id } ?: Account()

    fun getCategory(id: Int): Category =
        categories.firstOrNull { it.id == id } ?: Category()
}
