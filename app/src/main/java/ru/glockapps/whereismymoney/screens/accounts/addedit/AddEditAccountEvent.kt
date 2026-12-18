package ru.glockapps.whereismymoney.screens.accounts.addedit

import androidx.compose.ui.graphics.Color
import ru.glockapps.whereismymoney.model.enums.account.AccountType
import ru.glockapps.whereismymoney.model.database.entities.AccountGroup
import java.util.Currency

sealed interface AddEditAccountEvent {
    data object SetAddingAccount : AddEditAccountEvent
    data class SetEditingAccount(val accountId: Int) : AddEditAccountEvent
    data object OpenCloseImagePicker : AddEditAccountEvent
    data class SetIcon(val name: String) : AddEditAccountEvent
    data class SetColor(val color: Color) : AddEditAccountEvent
    data class SetName(val name: String) : AddEditAccountEvent
    data class SetCurrency(val currency: Currency) : AddEditAccountEvent
    data class SetCountry(val countryCode: String?) : AddEditAccountEvent
    data class SetType(val type: AccountType) : AddEditAccountEvent
    data class SetBalance(val balance: String) : AddEditAccountEvent
    data class SetCreditLimit(val creditLimit: String) : AddEditAccountEvent
    data class SetHidden(val hidden: Boolean) : AddEditAccountEvent
    data class SetGroup(val accountGroup: AccountGroup) : AddEditAccountEvent
    data class SaveAccount(val navigateUp: () -> Boolean) : AddEditAccountEvent
}
