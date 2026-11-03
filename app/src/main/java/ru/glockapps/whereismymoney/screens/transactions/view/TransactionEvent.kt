package ru.glockapps.whereismymoney.screens.transactions.view

import ru.glockapps.whereismymoney.model.database.entities.Transaction
import java.time.LocalDate

sealed interface TransactionEvent {
    object CloseTransactionContextMenu : TransactionEvent
    data class OpenTransactionContextMenu (val transaction: Transaction) : TransactionEvent

    data class SetAccountId(val accountId: Int) : TransactionEvent
    data class SetCategoryId(val categoryId: Int) : TransactionEvent
    data class SetPeriod(val dateFrom: LocalDate, val dateTo: LocalDate) : TransactionEvent

    object ClearPeriod : TransactionEvent
    data class SetSearchQuery(val query: String) : TransactionEvent
    data class ApplyCategoryFilter(val selectedCategoryIds: Set<Int>) : TransactionEvent
    data class RemoveTransaction (val transaction: Transaction) : TransactionEvent
    data class RemoveTransactionConfirmed (val transaction: Transaction) : TransactionEvent
    object RemoveTransactionCancelled : TransactionEvent
}
