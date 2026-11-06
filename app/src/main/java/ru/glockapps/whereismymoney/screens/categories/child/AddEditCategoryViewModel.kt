package ru.glockapps.whereismymoney.screens.categories.child

import androidx.compose.ui.graphics.toColorLong
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import ru.glockapps.whereismymoney.common.snackbar.SnackbarManager
import ru.glockapps.whereismymoney.common.snackbar.SnackbarMessage.ResourceSnackbar
import ru.glockapps.whereismymoney.main.WhereIsMyMoneyViewModel
import ru.glockapps.whereismymoney.model.database.AppDatabase
import ru.glockapps.whereismymoney.model.database.entities.Category
import javax.inject.Inject
import ru.glockapps.whereismymoney.R.string as AppText

@HiltViewModel
class AddEditCategoryViewModel @Inject constructor(
    private val appDatabase: AppDatabase,
) : WhereIsMyMoneyViewModel(appDatabase) {

    private val categoryDao = appDatabase.categoryDao()
    private val editedCategoryId = MutableStateFlow<Int?>(null)
    private val _state = MutableStateFlow(AddEditCategoryState())

    /** Screen closes after a successful save, repeated taps (double tap on a slow device) must not save again */
    private var saved = false

    @OptIn(ExperimentalCoroutinesApi::class)
    val state = combine(
        _state,
        categoryDao.selectActiveParentCategories(),
        editedCategoryId.flatMapLatest {
            it?.let(categoryDao::selectActiveChildCategories) ?: flowOf(null)
        },
        editedCategoryId.flatMapLatest {
            it?.let(categoryDao::selectArchivedChildCategories) ?: flowOf(null)
        }
    ) { state, activeCategories, activeChildCategories, archivedChildCategories ->
        state.copy(
            categories = activeCategories,
            activeChildCategories = activeChildCategories ?: emptyList(),
            archivedChildCategories = archivedChildCategories ?: emptyList(),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AddEditCategoryState())

    fun onEvent(event: AddEditCategoryEvent) {
        when (event) {
            is AddEditCategoryEvent.SetEditingCategory -> {
                editedCategoryId.value = event.categoryId

                launchCatching {
                    val category = categoryDao.selectCategoryByIdOnce(event.categoryId)
                    _state.update {
                        it.copy(
                            editedCategory = category,
                            categoryName = category.name,
                            categoryType = category.type,
                            iconName = category.iconName,
                            colorLong = category.colorLong,
                        )
                    }
                }
            }

            is AddEditCategoryEvent.SetParentCategory -> {
                _state.update { it.copy(parentCategoryId = event.categoryId) }
            }

            is AddEditCategoryEvent.SetPosition -> {
                _state.update { it.copy(position = event.position) }
            }

            is AddEditCategoryEvent.HideShowArchived -> {
                val newState = state.value.showingArchived.not()
                _state.update { it.copy(showingArchived = newState) }
            }

            is AddEditCategoryEvent.OpenParentContextMenu -> {
                _state.update { it.copy(showingParentContextMenu = true) }
            }

            is AddEditCategoryEvent.CloseParentContextMenu -> {
                _state.update { it.copy(showingParentContextMenu = false) }
            }

            is AddEditCategoryEvent.OpenChildContextMenu -> {
                _state.update { it.copy(showingChildContextMenu = true, selectedCategory = event.selectedCategory) }
            }

            is AddEditCategoryEvent.CloseChildContextMenu -> {
                _state.update { it.copy(showingChildContextMenu = false) }
            }

            is AddEditCategoryEvent.OpenCloseImagePicker -> {
                val newState = state.value.showingImagePicker.not()
                _state.update { it.copy(showingImagePicker = newState) }
            }

            is AddEditCategoryEvent.SetColor -> {
                _state.update { it.copy(colorLong = event.color.toColorLong()) }
            }

            is AddEditCategoryEvent.SetIcon -> {
                _state.update { it.copy(iconName = event.iconName) }
            }

            is AddEditCategoryEvent.SetName -> {
                _state.update { it.copy(categoryName = event.categoryName) }
            }

            is AddEditCategoryEvent.SaveCategory -> {
                if (saved) return
                val navigateUp = event.navigateUp

                if (state.value.categoryName.trim().isEmpty()) {
                    SnackbarManager.showMessage(
                        ResourceSnackbar(AppText.expenses_category_name_empty),
                    )
                } else {
                    saved = true
                    if (state.value.isAddingCategory) {
                        // New category
                        val category = Category(
                            id = 0,
                            name = state.value.categoryName.trim(),
                            type = state.value.categoryType,
                            iconName = state.value.iconName,
                            colorLong = state.value.colorLong,
                            parentCategoryId = state.value.parentCategoryId,
                            position = state.value.position ?: 0,
                        )

                        launchCatching { categoryDao.insert(category) }
                    } else {
                        // Editing category
                        state.value.editedCategory?.let { editedCategory ->
                            val category = editedCategory.copy(
                                name = state.value.categoryName.trim(),
                                iconName = state.value.iconName,
                                colorLong = state.value.colorLong,
                            )

                            launchCatching { categoryDao.update(category) }
                        }
                    }

                    navigateUp()
                }
            }

            is AddEditCategoryEvent.SetCategoryType -> {
                _state.update { it.copy(categoryType = event.categoryType) }
            }

            is AddEditCategoryEvent.ArchiveCategory -> {
                _state.update { it.copy(archivingCategory = true, selectedCategory = event.selectedCategory) }
            }

            is AddEditCategoryEvent.ArchiveCategoryConfirmationReceived -> {
                val category = event.selectedCategory.copy(archived = true)
                launchCatching {
                    categoryDao.update(category)
                    updateAllPositions()
                    updateArchivedPositions()
                }

                _state.update { it.copy(archivingCategory = false) }

                event.navigateUp?.let { navigateUp ->
                    navigateUp()
                }
            }

            is AddEditCategoryEvent.ArchiveCategoryCancelled -> {
                _state.update { it.copy(archivingCategory = false) }
            }

            is AddEditCategoryEvent.ConvertToCategory -> {
                _state.update { it.copy(convertingToCategory = true, selectedCategory = event.selectedCategory) }
            }

            is AddEditCategoryEvent.ConvertToCategoryConfirmationReceived -> {
                val position = state.value.categories.size + 1
                val category = event.selectedCategory.copy(parentCategoryId = null, position = position)
                launchCatching { categoryDao.update(category) }
                updateAllPositions()

                _state.update { it.copy(convertingToCategory = false) }
            }

            is AddEditCategoryEvent.ConvertToCategoryCancelled -> {
                _state.update { it.copy(convertingToCategory = false) }
            }

            is AddEditCategoryEvent.ConvertToChildCategory -> {
                _state.update { it.copy(convertingToChildCategory = true) }
            }

            is AddEditCategoryEvent.ConvertToChildCategoryCancelled -> {
                _state.update { it.copy(convertingToChildCategory = false) }
            }

            is AddEditCategoryEvent.ConvertToChildCategoryConfirmationReceived -> {
                val newParentCategoryId = event.targetCategoryId

                state.value.editedCategory?.let { parentCategory ->
                    if (newParentCategoryId == parentCategory.id) return@let

                    launchCatching {
                        var newPosition = categoryDao.selectActiveChildCategoriesOnce(newParentCategoryId).size + 1

                        val categoriesToConvert = listOf(
                            listOf(
                                parentCategory.copy(parentCategoryId = newParentCategoryId, position = newPosition)
                                    .also { newPosition++ }),
                            state.value.activeChildCategories
                                .map {
                                    it.copy(parentCategoryId = newParentCategoryId, position = newPosition)
                                        .also { newPosition++ }
                                },
                            state.value.archivedChildCategories
                                .map {
                                    it.copy(parentCategoryId = newParentCategoryId, position = newPosition)
                                        .also { newPosition++ }
                                }
                        ).flatten()

                        categoriesToConvert.forEach { categoryDao.update(it) }
                        updateAllPositions()
                    }
                }

                event.navigateUp?.let { navigateUp ->
                    navigateUp()
                }
            }

            is AddEditCategoryEvent.RemoveCategory -> {
                _state.update { it.copy(removingCategory = true, selectedCategory = event.selectedCategory) }
            }

            is AddEditCategoryEvent.RemoveCategoryConfirmationReceived -> {
                val category = event.selectedCategory.copy(position = 0)
                launchCatching {
                    appDatabase.withTransaction {
                        categoryDao.deleteChildCategories(category.id)
                        categoryDao.delete(category)
                    }
                    updateAllPositions()
                }

                _state.update { it.copy(removingCategory = false) }

                event.navigateUp?.let { navigateUp ->
                    navigateUp()
                }
            }

            is AddEditCategoryEvent.RemoveCategoryCancelled -> {
                _state.update { it.copy(removingCategory = false) }
            }

            is AddEditCategoryEvent.UnarchiveCategory -> {
                _state.update { it.copy(unarchivingCategory = true, selectedCategory = event.selectedCategory) }
            }

            is AddEditCategoryEvent.UnarchiveCategoryConfirmationReceived -> {
                val position = when (event.selectedCategory.parentCategoryId != null) {
                    true -> state.value.activeChildCategories.size + 1
                    false -> state.value.categories.size + 1
                }
                val category = event.selectedCategory.copy(archived = false, position = position)
                launchCatching {
                    categoryDao.update(category)
                    updateArchivedPositions()
                }

                _state.update { it.copy(unarchivingCategory = false, selectedCategory = event.selectedCategory) }

                event.navigateUp?.let { navigateUp ->
                    navigateUp()
                }
            }

            is AddEditCategoryEvent.UnarchiveCategoryCancelled -> {
                _state.update { it.copy(unarchivingCategory = false) }
            }

            is AddEditCategoryEvent.ReorderChildCategories -> {
                // Position starts from 1, not 0. Only changed categories are saved
                val reordered = event.categories
                    .mapIndexed { index, category -> category.copy(position = index + 1) }
                    .filterIndexed { index, category -> event.categories[index].position != category.position }

                launchCatching { categoryDao.update(reordered) }
            }
        }
    }

    private fun updateAllPositions() {
        launchCatching {
            val parentCategories = categoryDao.selectActiveParentCategoriesOnce(state.value.categoryType)
            updatePositions(parentCategories)

            editedCategoryId.value?.let { parentCategoryId ->
                val childCategories = categoryDao.selectActiveChildCategoriesOnce(parentCategoryId)
                updatePositions(childCategories)
            }
        }
    }

    private suspend fun updateArchivedPositions() {
        val archivedCategories = categoryDao.selectArchivedParentCategoriesOnce(state.value.categoryType)
        updatePositions(archivedCategories)

        editedCategoryId.value?.let { parentCategoryId ->
            val childCategories = categoryDao.selectArchivedChildCategoriesOnce(parentCategoryId)
            updatePositions(childCategories)
        }
    }

    private suspend fun updatePositions(categories: List<Category>) {
        val categoriesToUpdate = categories.sortedBy { it.position }
            .mapIndexed { index, category -> category.copy(position = index + 1) }

        categoryDao.update(categoriesToUpdate)
    }
}
