package ru.glockapps.whereismymoney.screens.transactions.view

import ru.glockapps.whereismymoney.model.database.entities.Account
import ru.glockapps.whereismymoney.model.database.entities.Category
import ru.glockapps.whereismymoney.model.database.entities.Transaction

data class TransactionsState(
    val transactions: List<Transaction> = emptyList(),
    val accounts: List<Account> = emptyList(),
    val categories: List<Category> = emptyList(),

    val selectedTransaction: Transaction? = null,
    val showingContextMenu: Boolean = false,
    val removingTransaction: Boolean = false
) {
    val transactionsSorted: List<Transaction>
        get() = transactions.sortedByDescending { it.creationTime }

    fun getAccount(id: Int): Account =
        accounts.firstOrNull { it.id == id } ?: Account()

    fun getCategory(id: Int): Category =
        categories.firstOrNull { it.id == id } ?: Category()
}
