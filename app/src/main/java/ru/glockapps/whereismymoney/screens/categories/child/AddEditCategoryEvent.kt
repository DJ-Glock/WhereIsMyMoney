package ru.glockapps.whereismymoney.screens.categories.child

import androidx.compose.ui.graphics.Color
import ru.glockapps.whereismymoney.model.database.entities.Category
import ru.glockapps.whereismymoney.model.enums.category.CategoryType

sealed interface AddEditCategoryEvent {
    data object OpenCloseImagePicker : AddEditCategoryEvent
    data class SetName(val categoryName: String) : AddEditCategoryEvent
    data class SetIcon(val iconName: String) : AddEditCategoryEvent
    data class SetColor(val color: Color) : AddEditCategoryEvent
    data class SetCategoryType(val categoryType: CategoryType) : AddEditCategoryEvent
    data class SetEditingCategory(val categoryId: Int) : AddEditCategoryEvent
    data class SetParentCategory(val categoryId: Int) : AddEditCategoryEvent
    data class SetPosition(val position: Int) : AddEditCategoryEvent
    data class SaveCategory(val navigateUp: () -> Boolean) : AddEditCategoryEvent

    data object OpenParentContextMenu : AddEditCategoryEvent
    data object CloseParentContextMenu : AddEditCategoryEvent
    data class OpenChildContextMenu(val selectedCategory: Category) : AddEditCategoryEvent

    data class ArchiveCategory(val selectedCategory: Category) : AddEditCategoryEvent
    data object ArchiveCategoryCancelled : AddEditCategoryEvent
    data class ArchiveCategoryConfirmationReceived(
        val selectedCategory: Category,
        val navigateUp: (() -> Boolean)? = null
    ) : AddEditCategoryEvent

    data object ConvertToChildCategory : AddEditCategoryEvent
    data object ConvertToChildCategoryCancelled : AddEditCategoryEvent
    data class ConvertToChildCategoryConfirmationReceived(
        val targetCategoryId: Int,
        val navigateUp: (() -> Boolean)? = null
    ) : AddEditCategoryEvent

    data class ConvertToCategory(val selectedCategory: Category) : AddEditCategoryEvent
    data class ConvertToCategoryConfirmationReceived(val selectedCategory: Category) : AddEditCategoryEvent
    data object ConvertToCategoryCancelled : AddEditCategoryEvent

    data class UnarchiveCategory(val selectedCategory: Category) : AddEditCategoryEvent
    data object UnarchiveCategoryCancelled : AddEditCategoryEvent
    data class UnarchiveCategoryConfirmationReceived(
        val selectedCategory: Category,
        val navigateUp: (() -> Boolean)? = null
    ) : AddEditCategoryEvent

    data class RemoveCategory(val selectedCategory: Category) : AddEditCategoryEvent
    data object RemoveCategoryCancelled : AddEditCategoryEvent
    data class RemoveCategoryConfirmationReceived(
        val selectedCategory: Category,
        val navigateUp: (() -> Boolean)? = null
    ) : AddEditCategoryEvent

    data object CloseChildContextMenu : AddEditCategoryEvent
    data object HideShowArchived : AddEditCategoryEvent

    data class MoveCategory(val categoryDown: Category, val categoryUp: Category) : AddEditCategoryEvent
}
