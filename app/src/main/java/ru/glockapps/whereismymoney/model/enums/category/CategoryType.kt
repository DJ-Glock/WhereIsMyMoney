package ru.glockapps.whereismymoney.model.enums.category

import ru.glockapps.whereismymoney.R.string as AppText

enum class CategoryType(val resourceId: Int) {
    INCOME(AppText.income),
    EXPENSE(AppText.expense),
}
