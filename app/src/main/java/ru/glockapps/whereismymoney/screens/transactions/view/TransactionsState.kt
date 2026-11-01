package ru.glockapps.whereismymoney.screens.transactions.view

import ru.glockapps.whereismymoney.model.database.entities.Account
import ru.glockapps.whereismymoney.model.database.entities.Category
import ru.glockapps.whereismymoney.model.database.entities.Transaction
import java.time.LocalDate

data class TransactionsState(
    val transactions: List<Transaction> = emptyList(),
    val accounts: List<Account> = emptyList(),
    val categories: List<Category> = emptyList(),

    val searchQuery: String = "",

    val selectedTransaction: Transaction? = null,
    val showingContextMenu: Boolean = false,
    val removingTransaction: Boolean = false
) {
    fun getAccount(id: Int): Account =
        accounts.firstOrNull { it.id == id } ?: Account()

    fun getCategory(id: Int): Category =
        categories.firstOrNull { it.id == id } ?: Category()

    val groupedTransactions: Map<LocalDate, List<Transaction>> =
        transactions.sortedByDescending { it.creationTime }.groupBy { it.creationDate.withDayOfMonth(1) }
}
