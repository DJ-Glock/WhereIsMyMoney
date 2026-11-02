package ru.glockapps.whereismymoney.screens.categories

import ru.glockapps.whereismymoney.model.database.entities.Category

sealed interface CategoriesEvent {
    data object PreviousMonth : CategoriesEvent
    data object NextMonth : CategoriesEvent
    data object EnableDisableEditingMode : CategoriesEvent
    data object SwitchCategoryType: CategoriesEvent
    data object HideShowArchived: CategoriesEvent
    data class ReorderCategories(val categories: List<Category>) : CategoriesEvent
}
