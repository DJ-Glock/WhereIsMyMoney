package ru.glockapps.whereismymoney.model.enums.category

import androidx.annotation.Keep
import ru.glockapps.whereismymoney.R.string as AppText

@Keep
enum class CategoryType(val resourceId: Int) {
    INCOME(AppText.income),
    EXPENSE(AppText.expense),
}
