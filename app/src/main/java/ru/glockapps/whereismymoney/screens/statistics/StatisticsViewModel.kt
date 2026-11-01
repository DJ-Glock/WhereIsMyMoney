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
    private val periodType = MutableStateFlow(StatisticsPeriodType.MONTHLY)
    private val categoryType = MutableStateFlow(CategoryType.EXPENSE)

    private val period = combine(selectedMonth, periodType) { month, periodType -> month to periodType }

    @OptIn(ExperimentalCoroutinesApi::class)
    val state = combine(
        period,
        categoryType,
        period.flatMapLatest { (month, periodType) ->
            categoryDao.selectActiveParentCategoriesWithSummary(
                StatisticsState.periodStart(month, periodType),
                StatisticsState.periodEnd(month, periodType),
            ).map { categoriesAndAmounts ->
                categoriesAndAmounts
                    .filter { it.value > 0.0 }
                    .toList()
                    .sortedByDescending { it.second }
            }
        },
        settingsDao.selectSettings(),
    ) { (month, periodType), type, categoriesAndAmounts, settings: Settings ->
        StatisticsState(
            categoriesAndAmounts = categoriesAndAmounts,
            settings = settings,
            selectedMonth = month,
            periodType = periodType,
            categoryType = type,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StatisticsState())

    fun onEvent(event: StatisticsEvent) {
        when (event) {
            is StatisticsEvent.PreviousPeriod -> selectedMonth.update {
                when (periodType.value) {
                    StatisticsPeriodType.MONTHLY -> it.minusMonths(1)
                    StatisticsPeriodType.YEARLY -> it.minusYears(1)
                }
            }

            is StatisticsEvent.NextPeriod -> selectedMonth.update {
                when (periodType.value) {
                    StatisticsPeriodType.MONTHLY -> it.plusMonths(1)
                    StatisticsPeriodType.YEARLY -> it.plusYears(1)
                }
            }

            is StatisticsEvent.SetPeriodType -> periodType.value = event.periodType

            is StatisticsEvent.SwitchCategoryType -> categoryType.update {
                when (it) {
                    CategoryType.EXPENSE -> CategoryType.INCOME
                    CategoryType.INCOME -> CategoryType.EXPENSE
                }
            }
        }
    }
}
