package ru.glockapps.whereismymoney.screens.categories

sealed interface CategoriesEvent {
    data object PreviousMonth : CategoriesEvent
    data object NextMonth : CategoriesEvent
    data object EnableDisableEditingMode : CategoriesEvent
    data object SwitchCategoryType: CategoriesEvent
    data object HideShowArchived: CategoriesEvent
}
