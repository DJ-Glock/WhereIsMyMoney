package ru.glockapps.whereismymoney.screens.transactions.add

import ru.glockapps.whereismymoney.model.database.entities.Account
import ru.glockapps.whereismymoney.model.database.entities.Category
import ru.glockapps.whereismymoney.model.enums.transaction.TransactionType
import java.time.LocalDateTime

sealed interface AddTransactionEvent {
    class SetSelectedCategoryId(val id: Int) : AddTransactionEvent
    class SetSourceAccountId(val id: Int) : AddTransactionEvent
    class SetTargetAccountId(val id: Int) : AddTransactionEvent

    class SetTransactionType(val newType: TransactionType) : AddTransactionEvent
    object SwitchTransactionType : AddTransactionEvent
    object OpenContextMenu : AddTransactionEvent
    object CloseContextMenu : AddTransactionEvent

    object OpenSourceAccountPopup : AddTransactionEvent
    object OpenTargetAccountPopup : AddTransactionEvent
    object CloseAccountsPopup : AddTransactionEvent

    object OpenCategoriesPopup : AddTransactionEvent
    object CloseCategoriesPopup : AddTransactionEvent

    class SetDateTime(val date: LocalDateTime) : AddTransactionEvent
    object OpenDatePicker : AddTransactionEvent
    object CloseDatePicker : AddTransactionEvent
    object OpenTimePicker : AddTransactionEvent
    object CloseTimePicker : AddTransactionEvent

    class SetSourceAccount(val account: Account) : AddTransactionEvent
    class SetTargetAccount(val account: Account) : AddTransactionEvent
    class SetCategory(val category: Category) : AddTransactionEvent
    class SetChildCategory(val category: Category) : AddTransactionEvent
    class SetNote(val text: String) : AddTransactionEvent

    object SelectAmount : AddTransactionEvent
    object SelectTargetAmount : AddTransactionEvent

    class PressNumericButton(val buttonValue: String) : AddTransactionEvent
    object PressBackspaceButton : AddTransactionEvent
    object PressNegativeButton : AddTransactionEvent
    object PressDecimalSeparatorButton : AddTransactionEvent
    object PressPlusButton : AddTransactionEvent
    object PressMinusButton : AddTransactionEvent
    object PressMultiplyButton : AddTransactionEvent
    object PressDivideButton : AddTransactionEvent
    object PressEqualsButton : AddTransactionEvent
    object ResetCalculator : AddTransactionEvent
    class SaveTransaction(val navigateUp: () -> Boolean) : AddTransactionEvent
}
