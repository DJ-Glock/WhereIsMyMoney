package ru.glockapps.whereismymoney.model.enums.transaction

import androidx.annotation.Keep

@Keep
enum class TransactionType {
    EXPENSE,
    INCOME,
    TRANSFER,
    REFUND,
    CORRECTION,
}
