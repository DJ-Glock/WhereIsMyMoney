package ru.glockapps.whereismymoney.screens.scheduled

import ru.glockapps.whereismymoney.model.database.entities.ScheduledTransaction
import java.time.LocalDate

sealed interface ScheduledEvent {
    data class SelectDate(val date: LocalDate) : ScheduledEvent
    object CloseTransactionContextMenu : ScheduledEvent
    data class OpenTransactionContextMenu (val transaction: ScheduledTransaction) : ScheduledEvent

    data class AddTransaction (val scheduledTransaction: ScheduledTransaction) : ScheduledEvent
    data class SkipTransaction (val scheduledTransaction: ScheduledTransaction) : ScheduledEvent
    data class RemoveTransaction (val scheduledTransaction: ScheduledTransaction) : ScheduledEvent
    data class RemoveTransactionConfirmed (val scheduledTransaction: ScheduledTransaction) : ScheduledEvent
    object RemoveTransactionCancelled : ScheduledEvent

    /** Switches between the list and the calendar, the mode is saved in settings */
    data object SwitchViewMode : ScheduledEvent

    /** Takes the current date again when the screen is shown, the app can be resumed on another day */
    data object RefreshDate : ScheduledEvent
    data object PreviousMonth : ScheduledEvent
    data object NextMonth : ScheduledEvent
}
