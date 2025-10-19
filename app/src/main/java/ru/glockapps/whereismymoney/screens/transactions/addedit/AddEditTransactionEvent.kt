package ru.glockapps.whereismymoney.screens.transactions.addedit

import ru.glockapps.whereismymoney.model.database.entities.Account
import ru.glockapps.whereismymoney.model.database.entities.Category
import ru.glockapps.whereismymoney.model.enums.transaction.TransactionType
import java.time.LocalDateTime

sealed interface AddEditTransactionEvent {
    class SetEditedTransactionId(val id: Int) : AddEditTransactionEvent
    class SetParentCategoryId(val id: Int) : AddEditTransactionEvent
    class SetSourceAccountId(val id: Int) : AddEditTransactionEvent
    class SetTargetAccountId(val id: Int) : AddEditTransactionEvent

    class SetEditTransactionType(val newType: TransactionType) : AddEditTransactionEvent
    object SwitchEditTransactionType : AddEditTransactionEvent
    object OpenContextMenu : AddEditTransactionEvent
    object CloseContextMenu : AddEditTransactionEvent

    object OpenSourceAccountPopup : AddEditTransactionEvent
    object OpenTargetAccountPopup : AddEditTransactionEvent
    object CloseAccountsPopup : AddEditTransactionEvent

    object OpenCategoriesPopup : AddEditTransactionEvent
    object CloseCategoriesPopup : AddEditTransactionEvent

    class SetDateTime(val date: LocalDateTime) : AddEditTransactionEvent
    object OpenDatePicker : AddEditTransactionEvent
    object CloseDatePicker : AddEditTransactionEvent
    object OpenTimePicker : AddEditTransactionEvent
    object CloseTimePicker : AddEditTransactionEvent

    class SetSourceAccount(val account: Account) : AddEditTransactionEvent
    class SetTargetAccount(val account: Account) : AddEditTransactionEvent
    class SetCategory(val category: Category) : AddEditTransactionEvent
    class SetChildCategory(val category: Category) : AddEditTransactionEvent
    class SetNote(val text: String) : AddEditTransactionEvent

    object SelectAmount : AddEditTransactionEvent
    object SelectTargetAmount : AddEditTransactionEvent

    class PressNumericButton(val buttonValue: String) : AddEditTransactionEvent
    object PressBackspaceButton : AddEditTransactionEvent
    object PressNegativeButton : AddEditTransactionEvent
    object PressDecimalSeparatorButton : AddEditTransactionEvent
    object PressPlusButton : AddEditTransactionEvent
    object PressMinusButton : AddEditTransactionEvent
    object PressMultiplyButton : AddEditTransactionEvent
    object PressDivideButton : AddEditTransactionEvent
    object PressEqualsButton : AddEditTransactionEvent
    object ResetCalculator : AddEditTransactionEvent
    class SaveTransaction(val navigateUp: () -> Boolean) : AddEditTransactionEvent
}
