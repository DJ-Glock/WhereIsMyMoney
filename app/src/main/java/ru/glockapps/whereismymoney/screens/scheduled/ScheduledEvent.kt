package ru.glockapps.whereismymoney.screens.scheduled

import ru.glockapps.whereismymoney.model.database.entities.ScheduledTransaction

sealed interface ScheduledEvent {
    object CloseTransactionContextMenu : ScheduledEvent
    data class OpenTransactionContextMenu (val transaction: ScheduledTransaction) : ScheduledEvent

    data class AddTransaction (val scheduledTransaction: ScheduledTransaction) : ScheduledEvent
    data class SkipTransaction (val scheduledTransaction: ScheduledTransaction) : ScheduledEvent
    data class RemoveTransaction (val scheduledTransaction: ScheduledTransaction) : ScheduledEvent
    data class RemoveTransactionConfirmed (val scheduledTransaction: ScheduledTransaction) : ScheduledEvent
    object RemoveTransactionCancelled : ScheduledEvent
}
