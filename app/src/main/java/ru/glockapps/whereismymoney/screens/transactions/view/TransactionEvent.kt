package ru.glockapps.whereismymoney.screens.transactions.view

import ru.glockapps.whereismymoney.model.database.entities.Transaction
import java.time.LocalDate

sealed interface TransactionEvent {
    object CloseTransactionContextMenu : TransactionEvent
    data class OpenTransactionContextMenu (val transaction: Transaction) : TransactionEvent

    data class SetAccountId(val accountId: Int) : TransactionEvent
    data class SetCategoryId(val categoryId: Int) : TransactionEvent
    data class SetPeriod(val dateFrom: LocalDate, val dateTo: LocalDate) : TransactionEvent

    /** Account filter with only [accountIds] selected, e.g. taken over from the statistics screen */
    data class SetSelectedAccounts(val accountIds: Set<Int>) : TransactionEvent

    object ClearPeriod : TransactionEvent
    data class SetSearchQuery(val query: String) : TransactionEvent
    /** [selectedAccountIds] = null keeps the account filter as it is */
    data class ApplyFilter(
        val selectedCategoryIds: Set<Int>,
        val selectedAccountIds: Set<Int>? = null,
    ) : TransactionEvent
    data class RemoveTransaction (val transaction: Transaction) : TransactionEvent
    data class RemoveTransactionConfirmed (val transaction: Transaction) : TransactionEvent
    object RemoveTransactionCancelled : TransactionEvent
}
