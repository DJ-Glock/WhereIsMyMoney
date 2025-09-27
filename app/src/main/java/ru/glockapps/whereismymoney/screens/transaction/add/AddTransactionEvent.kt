package ru.glockapps.whereismymoney.screens.transaction.add

sealed interface AddTransactionEvent {
    object SwitchTransactionType : AddTransactionEvent
    object OpenContextMenu : AddTransactionEvent
}
