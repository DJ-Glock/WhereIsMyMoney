package ru.glockapps.whereismymoney.screens.transactions.addedit

import ru.glockapps.whereismymoney.model.database.entities.Account
import ru.glockapps.whereismymoney.model.database.entities.Category
import ru.glockapps.whereismymoney.model.enums.transaction.HolidayStrategy
import ru.glockapps.whereismymoney.model.enums.transaction.IntervalType
import ru.glockapps.whereismymoney.model.enums.transaction.TransactionType
import java.time.LocalDateTime

sealed interface AddEditTransactionEvent {
    class SetEditedTransactionId(val id: Int) : AddEditTransactionEvent
    class SetEditedScheduledTransactionId(val id: Int) : AddEditTransactionEvent
    class SetRefundedTransactionId(val id: Int) : AddEditTransactionEvent
    data class SetBankDraftId(val id: String) : AddEditTransactionEvent
    class SetParentCategoryId(val id: Int) : AddEditTransactionEvent
    class SetSourceAccountId(val id: Int) : AddEditTransactionEvent
    class SetTargetAccountId(val id: Int) : AddEditTransactionEvent

    class SetEditTransactionType(val newType: TransactionType) : AddEditTransactionEvent
    object SwitchEditTransactionType : AddEditTransactionEvent
    object SwitchSchedulingTransaction : AddEditTransactionEvent
    object OpenContextMenu : AddEditTransactionEvent
    object CloseContextMenu : AddEditTransactionEvent

    object OpenSourceAccountPopup : AddEditTransactionEvent
    object OpenTargetAccountPopup : AddEditTransactionEvent
    object CloseAccountsPopup : AddEditTransactionEvent

    class OpenCategoriesPopup(val lineId: Int = 0) : AddEditTransactionEvent
    object CloseCategoriesPopup : AddEditTransactionEvent

    class SetDateTime(val date: LocalDateTime) : AddEditTransactionEvent
    object OpenDatePicker : AddEditTransactionEvent
    object CloseDatePicker : AddEditTransactionEvent
    object OpenTimePicker : AddEditTransactionEvent
    object CloseTimePicker : AddEditTransactionEvent

    class SetSourceAccount(val account: Account) : AddEditTransactionEvent
    class SetTargetAccount(val account: Account) : AddEditTransactionEvent
    class SetChildCategory(val category: Category, val lineId: Int? = null) : AddEditTransactionEvent
    class SetNote(val text: String) : AddEditTransactionEvent
    class SetIntervalType(val type: IntervalType) : AddEditTransactionEvent
    class SetIntervalCount(val text: String) : AddEditTransactionEvent
    class SetRepeatCount(val text: String) : AddEditTransactionEvent
    class SetHolidayStrategy(val strategy: HolidayStrategy) : AddEditTransactionEvent

    data object AddLine : AddEditTransactionEvent
    class RemoveLine(val id: Int) : AddEditTransactionEvent
    class SelectLine(val id: Int) : AddEditTransactionEvent
    object SelectAmount : AddEditTransactionEvent
    object SelectRate : AddEditTransactionEvent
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
    object DismissSubcategoryRequiredDialog : AddEditTransactionEvent
    object SaveTransaction : AddEditTransactionEvent
}
