package ru.glockapps.whereismymoney.screens.statistics

import ru.glockapps.whereismymoney.common.ext.getEndOfMonth
import ru.glockapps.whereismymoney.common.ext.getStartOfMonth
import ru.glockapps.whereismymoney.common.ext.getStartOfYear
import ru.glockapps.whereismymoney.common.models.currency.PriceFormatter
import ru.glockapps.whereismymoney.model.database.entities.Category
import ru.glockapps.whereismymoney.model.database.entities.Settings
import ru.glockapps.whereismymoney.model.enums.category.CategoryType
import java.time.LocalDate

data class StatisticsState(
    val categoriesAndAmounts: List<Pair<Category, Double>> = emptyList(),
    val settings: Settings = Settings(1, false, PriceFormatter.DEFAULT_CURRENCY),
    val selectedMonth: LocalDate = LocalDate.now().withDayOfMonth(1),
    val periodType: StatisticsPeriodType = StatisticsPeriodType.MONTHLY,
    val categoryType: CategoryType = CategoryType.EXPENSE,
    /** All active parent categories (both types), for the filter */
    val categories: List<Category> = emptyList(),
    /** Categories deselected in the filter */
    val excludedCategoryIds: Set<Int> = emptySet(),
) {
    /** Categories of the currently selected [categoryType] that are not filtered out */
    val shownCategoriesAndAmounts: List<Pair<Category, Double>>
        get() = categoriesAndAmounts.filter { it.first.type == categoryType && it.first.id !in excludedCategoryIds }

    /** Categories of the current [categoryType] offered in the filter dropdown */
    val filterCategories: List<Category>
        get() = categories.filter { it.type == categoryType }

    /** Ids of [filterCategories] currently selected in the filter */
    val selectedFilterCategoryIds: Set<Int>
        get() = filterCategories.map { it.id }.filter { it !in excludedCategoryIds }.toSet()

    /** True when some categories of the current type are hidden by the filter */
    val filterActive: Boolean
        get() = filterCategories.any { it.id in excludedCategoryIds }

    val total: Double
        get() = shownCategoriesAndAmounts.sumOf { it.second }

    val periodStart: LocalDate
        get() = periodStart(selectedMonth, periodType)

    val periodEnd: LocalDate
        get() = periodEnd(selectedMonth, periodType)

    companion object {
        /** 1st day of the month, or January 1 for yearly mode */
        fun periodStart(date: LocalDate, periodType: StatisticsPeriodType): LocalDate = when (periodType) {
            StatisticsPeriodType.MONTHLY -> date.getStartOfMonth()
            StatisticsPeriodType.YEARLY -> date.getStartOfYear()
        }

        /** Last day of the month, or December 31 for yearly mode */
        fun periodEnd(date: LocalDate, periodType: StatisticsPeriodType): LocalDate = when (periodType) {
            StatisticsPeriodType.MONTHLY -> date.getEndOfMonth()
            StatisticsPeriodType.YEARLY -> date.withMonth(12).withDayOfMonth(31)
        }
    }
}
