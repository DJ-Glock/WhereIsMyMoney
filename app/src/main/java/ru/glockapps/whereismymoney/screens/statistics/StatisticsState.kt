package ru.glockapps.whereismymoney.screens.statistics

import ru.glockapps.whereismymoney.common.ext.getEndOfMonth
import ru.glockapps.whereismymoney.common.ext.getStartOfMonth
import ru.glockapps.whereismymoney.common.ext.getStartOfYear
import ru.glockapps.whereismymoney.common.models.currency.PriceFormatter
import ru.glockapps.whereismymoney.model.database.entities.Account
import ru.glockapps.whereismymoney.model.database.entities.Category
import ru.glockapps.whereismymoney.model.database.entities.Settings
import ru.glockapps.whereismymoney.model.enums.category.CategoryType
import java.math.BigDecimal
import java.time.LocalDate

data class StatisticsState(
    val categoriesAndAmounts: List<Pair<Category, BigDecimal>> = emptyList(),
    val settings: Settings = Settings(1, false, PriceFormatter.DEFAULT_CURRENCY),
    val selectedMonth: LocalDate = LocalDate.now().withDayOfMonth(1),
    val periodType: StatisticsPeriodType = StatisticsPeriodType.MONTHLY,
    val customPeriod: Pair<LocalDate, LocalDate>? = null,
    val categoryType: CategoryType = CategoryType.EXPENSE,
    /** Active parent categories and archived ones with amounts (both types), for the filter */
    val categories: List<Category> = emptyList(),
    /** Categories deselected in the filter */
    val excludedCategoryIds: Set<Int> = emptySet(),
    /** Active accounts that are not hidden, for the filter */
    val accounts: List<Account> = emptyList(),
    /** Accounts deselected in the filter, their transactions are not counted */
    val excludedAccountIds: Set<Int> = emptySet(),
) {
    /** Categories of the currently selected [categoryType] that are not filtered out */
    val shownCategoriesAndAmounts: List<Pair<Category, BigDecimal>>
        get() = categoriesAndAmounts.filter { it.first.type == categoryType && it.first.id !in excludedCategoryIds }

    /** Categories of the current [categoryType] offered in the filter dropdown */
    val filterCategories: List<Category>
        get() = categories.filter { it.type == categoryType }

    /** Ids of [filterCategories] currently selected in the filter */
    val selectedFilterCategoryIds: Set<Int>
        get() = filterCategories.map { it.id }.filter { it !in excludedCategoryIds }.toSet()

    /** Ids of [accounts] currently selected in the filter */
    val selectedFilterAccountIds: Set<Int>
        get() = accounts.map { it.id }.filter { it !in excludedAccountIds }.toSet()

    /** True when some categories of the current type or some accounts are hidden by the filter */
    val filterActive: Boolean
        get() = filterCategories.any { it.id in excludedCategoryIds } || accounts.any { it.id in excludedAccountIds }

    val total: BigDecimal
        get() = shownCategoriesAndAmounts.sumOf { it.second }

    val periodStart: LocalDate
        get() = periodStart(selectedMonth, periodType, customPeriod)

    val periodEnd: LocalDate
        get() = periodEnd(selectedMonth, periodType, customPeriod)

    companion object {
        /** 1st day of the month, January 1 for yearly mode, or start of the custom period */
        fun periodStart(
            date: LocalDate,
            periodType: StatisticsPeriodType,
            customPeriod: Pair<LocalDate, LocalDate>? = null,
        ): LocalDate = when (periodType) {
            StatisticsPeriodType.MONTHLY -> date.getStartOfMonth()
            StatisticsPeriodType.YEARLY -> date.getStartOfYear()
            StatisticsPeriodType.CUSTOM -> customPeriod?.first ?: date.getStartOfMonth()
        }

        /** Last day of the month, December 31 for yearly mode, or end of the custom period */
        fun periodEnd(
            date: LocalDate,
            periodType: StatisticsPeriodType,
            customPeriod: Pair<LocalDate, LocalDate>? = null,
        ): LocalDate = when (periodType) {
            StatisticsPeriodType.MONTHLY -> date.getEndOfMonth()
            StatisticsPeriodType.YEARLY -> date.withMonth(12).withDayOfMonth(31)
            StatisticsPeriodType.CUSTOM -> customPeriod?.second ?: date.getEndOfMonth()
        }
    }
}
