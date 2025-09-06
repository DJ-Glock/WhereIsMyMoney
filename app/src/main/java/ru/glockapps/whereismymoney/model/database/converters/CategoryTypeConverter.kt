package ru.glockapps.whereismymoney.model.database.converters

import androidx.room.TypeConverter
import ru.glockapps.whereismymoney.model.enums.account.AccountType
import ru.glockapps.whereismymoney.model.enums.category.CategoryType

@Suppress("Unused")
class CategoryTypeConverter {
    @TypeConverter
    fun fromCategoryType(value: CategoryType): String = value.name

    @TypeConverter
    fun toCategoryType(value: String): CategoryType = CategoryType.valueOf(value)
}
