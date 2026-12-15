package ru.glockapps.whereismymoney.screens.categories

import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.glockapps.whereismymoney.common.ext.getEndOfMonth
import ru.glockapps.whereismymoney.common.ext.getStartOfMonth
import ru.glockapps.whereismymoney.main.WhereIsMyMoneyViewModel
import ru.glockapps.whereismymoney.model.database.AppDatabase
import ru.glockapps.whereismymoney.model.database.entities.Settings
import ru.glockapps.whereismymoney.model.enums.category.CategoryType
import java.time.LocalDate
import javax.inject.Inject

@HiltViewModel
class CategoriesViewModel @Inject constructor(appDatabase: AppDatabase) : WhereIsMyMoneyViewModel(appDatabase) {

    private val categoryDao = appDatabase.categoryDao()
    private val summaryDispatcher = appDatabase.queryExecutor.asCoroutineDispatcher()
    private val settingsDao = appDatabase.settingsDao()

    private val selectedMonth = MutableStateFlow<LocalDate>(LocalDate.now())
    private val settings = settingsDao.selectSettings()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), Settings())
    private val archivedCategories = categoryDao.selectArchivedParentCategories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    private val _state = MutableStateFlow(CategoriesState())

    @OptIn(ExperimentalCoroutinesApi::class)
    val state = combine(
        _state,
        selectedMonth.flatMapLatest {
            categoryDao.selectParentCategoriesWithSummary(
                dateFrom = it.getStartOfMonth(),
                dateTo = it.getEndOfMonth(),
                includeArchived = false,
            ).flowOn(summaryDispatcher)
        },
        archivedCategories,
        settings,
    ) { state, categoriesAndAmounts, archivedCategories, settings ->
        state.copy(
            categoriesAndAmounts = categoriesAndAmounts,
            archivedCategories = archivedCategories,
            settings = settings,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CategoriesState())

    fun onEvent(event: CategoriesEvent) {
        when (event) {
            is CategoriesEvent.SwitchCategoryType -> {
                val newCategoryType = when (state.value.categoryType) {
                    CategoryType.EXPENSE -> CategoryType.INCOME
                    CategoryType.INCOME -> CategoryType.EXPENSE
                }

                _state.update { it.copy(categoryType = newCategoryType) }
            }

            is CategoriesEvent.EnableDisableEditingMode -> {
                val newState = state.value.editingMode.not()
                _state.update { it.copy(editingMode = newState) }
            }

            is CategoriesEvent.HideShowArchived -> {
                val newState = state.value.showingArchived.not()
                _state.update { it.copy(showingArchived = newState) }
            }

            is CategoriesEvent.ReorderCategories -> {
                // Position starts from 1, not 0. Only changed categories are saved
                val reordered = event.categories
                    .mapIndexed { index, category -> category.copy(position = index + 1) }
                    .filterIndexed { index, category -> event.categories[index].position != category.position }
                if (reordered.isNotEmpty()) {
                    viewModelScope.launch { categoryDao.update(reordered) }
                }
            }

            is CategoriesEvent.PreviousMonth -> {
                val newMonth = state.value.selectedMonth.minusMonths(1)
                _state.update { it.copy(selectedMonth = newMonth) }
                selectedMonth.value = newMonth
            }

            is CategoriesEvent.NextMonth -> {
                val newMonth = state.value.selectedMonth.plusMonths(1)
                _state.update { it.copy(selectedMonth = newMonth) }
                selectedMonth.value = newMonth
            }
        }
    }
}
