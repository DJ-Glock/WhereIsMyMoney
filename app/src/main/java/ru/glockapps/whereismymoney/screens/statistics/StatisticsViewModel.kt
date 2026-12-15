package ru.glockapps.whereismymoney.screens.statistics

import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import ru.glockapps.whereismymoney.common.ext.getStartOfMonth
import ru.glockapps.whereismymoney.common.ext.isPositive
import ru.glockapps.whereismymoney.main.WhereIsMyMoneyViewModel
import ru.glockapps.whereismymoney.model.database.AppDatabase
import ru.glockapps.whereismymoney.model.database.entities.Category
import ru.glockapps.whereismymoney.model.database.entities.Settings
import ru.glockapps.whereismymoney.model.database.entities.sortedAccounts
import ru.glockapps.whereismymoney.model.enums.category.CategoryType
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import javax.inject.Inject

@HiltViewModel
class StatisticsViewModel @Inject constructor(appDatabase: AppDatabase) : WhereIsMyMoneyViewModel(appDatabase) {

    private val accountDao = appDatabase.accountDao()
    private val categoryDao = appDatabase.categoryDao()
    private val summaryDispatcher = appDatabase.queryExecutor.asCoroutineDispatcher()
    private val settingsDao = appDatabase.settingsDao()

    private val selectedMonth = MutableStateFlow(LocalDate.now().getStartOfMonth())
    private val periodType = MutableStateFlow(StatisticsPeriodType.MONTHLY)
    private val categoryType = MutableStateFlow(CategoryType.EXPENSE)

    /** Categories user deselected in the filter. Empty = all categories are shown. */
    private val excludedCategoryIds = MutableStateFlow<Set<Int>>(emptySet())

    /** Accounts user deselected in the filter. Empty = transactions of all accounts are counted. */
    private val excludedAccountIds = MutableStateFlow<Set<Int>>(emptySet())

    // Hidden accounts are never counted in statistics, so they are not offered in the filter
    private val filterAccounts = accountDao.selectActiveAccountsWithGroups()
        .map { groups -> groups.sortedAccounts().filterNot { it.hidden } }

    private val accountFilter = combine(filterAccounts, excludedAccountIds, ::Pair)

    /** Accounts left in the filter, null = filter is off. Accounts missing in the filter (archived) are not counted */
    private val selectedAccountIds = combine(filterAccounts, excludedAccountIds) { accounts, excluded ->
        if (excluded.isEmpty()) null else accounts.map { it.id }.filter { it !in excluded }
    }

    private val customPeriod = MutableStateFlow<Pair<LocalDate, LocalDate>?>(null)

    private data class PeriodSelection(
        val month: LocalDate,
        val periodType: StatisticsPeriodType,
        val customPeriod: Pair<LocalDate, LocalDate>?,
    ) {
        val start: LocalDate get() = StatisticsState.periodStart(month, periodType, customPeriod)
        val end: LocalDate get() = StatisticsState.periodEnd(month, periodType, customPeriod)
    }

    private val period = combine(selectedMonth, periodType, customPeriod, ::PeriodSelection)

    private data class CategoryFilter(
        val categoryType: CategoryType,
        val excludedCategoryIds: Set<Int>,
        val categories: List<Category>,
    )

    private val categoryFilter = combine(
        categoryType,
        excludedCategoryIds,
        categoryDao.selectActiveParentCategories(),
    ) { type, excluded, categories -> CategoryFilter(type, excluded, categories) }

    @OptIn(ExperimentalCoroutinesApi::class)
    val state = combine(
        period,
        categoryFilter,
        combine(period, selectedAccountIds, ::Pair).flatMapLatest { (period, selectedAccountIds) ->
            categoryDao.selectParentCategoriesWithSummary(
                dateFrom = period.start,
                dateTo = period.end,
                includeArchived = true,
                filterByAccounts = selectedAccountIds != null,
                accountIds = selectedAccountIds.orEmpty(),
            ).flowOn(summaryDispatcher)
                .map { categoriesAndAmounts ->
                    categoriesAndAmounts
                        .filter { it.value.isPositive() }
                        .toList()
                        .sortedByDescending { it.second }
                }
        },
        settingsDao.selectSettings(),
        accountFilter,
    ) { period, filter, categoriesAndAmounts, settings: Settings, (accounts, excludedAccountIds) ->
        StatisticsState(
            categoriesAndAmounts = categoriesAndAmounts,
            settings = settings,
            selectedMonth = period.month,
            periodType = period.periodType,
            customPeriod = period.customPeriod,
            categoryType = filter.categoryType,
            // Archived categories are offered in the filter only when they have amounts in this period
            categories = (filter.categories + categoriesAndAmounts.map { it.first })
                .distinctBy { it.id }
                .sortedBy { it.position },
            excludedCategoryIds = filter.excludedCategoryIds,
            accounts = accounts,
            excludedAccountIds = excludedAccountIds,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StatisticsState())

    fun onEvent(event: StatisticsEvent) {
        when (event) {
            is StatisticsEvent.PreviousPeriod -> shiftPeriod(-1)

            is StatisticsEvent.NextPeriod -> shiftPeriod(1)

            is StatisticsEvent.SetPeriodType -> periodType.value = event.periodType

            is StatisticsEvent.SetCustomPeriod -> {
                customPeriod.value = event.dateFrom to event.dateTo
                periodType.value = StatisticsPeriodType.CUSTOM
            }

            is StatisticsEvent.ApplyFilter -> {
                excludedCategoryIds.update { excluded ->
                    // keep exclusions of the other category type untouched
                    val ofCurrentType = state.value.filterCategories.map { it.id }.toSet()
                    (excluded - ofCurrentType) + (ofCurrentType - event.selectedCategoryIds)
                }
                event.selectedAccountIds?.let { selected ->
                    excludedAccountIds.value = state.value.accounts.map { it.id }.toSet() - selected
                }
            }

            is StatisticsEvent.SwitchCategoryType -> categoryType.update {
                when (it) {
                    CategoryType.EXPENSE -> CategoryType.INCOME
                    CategoryType.INCOME -> CategoryType.EXPENSE
                }
            }
        }
    }

    /** Moves the period back (-1) or forward (1). A custom period is moved by its own length */
    private fun shiftPeriod(direction: Long) {
        when (periodType.value) {
            StatisticsPeriodType.MONTHLY -> selectedMonth.update { it.plusMonths(direction) }

            StatisticsPeriodType.YEARLY -> selectedMonth.update { it.plusYears(direction) }

            StatisticsPeriodType.CUSTOM -> customPeriod.update { period ->
                period?.let { (start, end) ->
                    val days = (ChronoUnit.DAYS.between(start, end) + 1) * direction
                    start.plusDays(days) to end.plusDays(days)
                }
            }
        }
    }
}
