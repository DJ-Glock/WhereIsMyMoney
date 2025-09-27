package ru.glockapps.whereismymoney.screens.transaction.add

import ru.glockapps.whereismymoney.model.database.entities.Account
import ru.glockapps.whereismymoney.model.database.entities.Category
import ru.glockapps.whereismymoney.model.enums.transaction.TransactionType

data class AddTransactionState (
    val transactionType: TransactionType = TransactionType.EXPENSE,
    val accountId: Int? = null,
    val account: Account? = null,
    val targetAccount: Account? = null,
    val selectedCategory: Category? = null,
    val selectedSubcategory: Category? = null,
)
