package ru.glockapps.whereismymoney.screens.statistics

import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import ru.glockapps.whereismymoney.common.ext.getEndOfMonth
import ru.glockapps.whereismymoney.common.ext.getStartOfMonth
import ru.glockapps.whereismymoney.main.WhereIsMyMoneyViewModel
import ru.glockapps.whereismymoney.model.database.AppDatabase
import ru.glockapps.whereismymoney.model.database.entities.Settings
import ru.glockapps.whereismymoney.model.enums.category.CategoryType
import java.time.LocalDate
import javax.inject.Inject

@HiltViewModel
class StatisticsViewModel @Inject constructor(appDatabase: AppDatabase) : WhereIsMyMoneyViewModel(appDatabase) {

    private val categoryDao = appDatabase.categoryDao()
    private val settingsDao = appDatabase.settingsDao()

    private val selectedMonth = MutableStateFlow(LocalDate.now().getStartOfMonth())
    private val categoryType = MutableStateFlow(CategoryType.EXPENSE)

    @OptIn(ExperimentalCoroutinesApi::class)
    val state = combine(
        selectedMonth,
        categoryType,
        selectedMonth.flatMapLatest { month ->
            categoryDao.selectActiveParentCategoriesWithSummary(month.getStartOfMonth(), month.getEndOfMonth())
                .map { categoriesAndAmounts ->
                    categoriesAndAmounts
                        .filter { it.value > 0.0 }
                        .toList()
                        .sortedByDescending { it.second }
                }
        },
        settingsDao.selectSettings(),
    ) { month, type, categoriesAndAmounts, settings: Settings ->
        StatisticsState(
            categoriesAndAmounts = categoriesAndAmounts,
            settings = settings,
            selectedMonth = month,
            categoryType = type,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StatisticsState())

    fun onEvent(event: StatisticsEvent) {
        when (event) {
            is StatisticsEvent.PreviousMonth -> selectedMonth.update { it.minusMonths(1) }
            is StatisticsEvent.NextMonth -> selectedMonth.update { it.plusMonths(1) }
            is StatisticsEvent.SwitchCategoryType -> categoryType.update {
                when (it) {
                    CategoryType.EXPENSE -> CategoryType.INCOME
                    CategoryType.INCOME -> CategoryType.EXPENSE
                }
            }
        }
    }
}
