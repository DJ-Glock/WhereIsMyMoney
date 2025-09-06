package ru.glockapps.whereismymoney.screens.categories.child

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.fromColorLong
import ru.glockapps.whereismymoney.model.database.entities.Category
import ru.glockapps.whereismymoney.model.enums.category.CategoryType

data class AddEditCategoryState(
    val categories: List<Category> = emptyList(),
    val activeChildCategories: List<Category> = emptyList(),
    val archivedChildCategories: List<Category> = emptyList(),
    val colorLong: Long = 0,
    val categoryName: String = "",
    val categoryType: CategoryType = CategoryType.EXPENSE,
    val iconName: String = "",
    val startedLoading: Boolean = false,
    val showingImagePicker: Boolean = false,
    val showingArchived: Boolean = false,
    val showingParentContextMenu: Boolean = false,
    val showingChildContextMenu: Boolean = false,
    val archivingCategory: Boolean = false,
    val convertingToCategory: Boolean = false,
    val convertingToChildCategory: Boolean = false,
    val removingCategory: Boolean = false,
    val unarchivingCategory: Boolean = false,
    val parentCategoryId: Int? = null,
    val selectedCategory: Category? = null,
    val editedCategory: Category? = null,
    val position: Int? = null,
) {
    val usedColors: List<Color>
        get() = categories
            .filterNot { it.archived }
            .map { it.colorLong }
            .toSet()
            .toList()
            .map { Color.fromColorLong(it) }

    val isChildCategory: Boolean
        get() = parentCategoryId != null

    val isAddingCategory: Boolean
        get() = editedCategory == null

    val targetCategories: List<Category>
        get() = categories.filter { it.type == categoryType }.filterNot { it == editedCategory }

    val archivedCategoriesExist: Boolean
        get() = archivedChildCategories.isNotEmpty()
}
