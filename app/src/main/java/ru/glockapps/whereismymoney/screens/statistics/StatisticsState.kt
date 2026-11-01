package ru.glockapps.whereismymoney.screens.statistics

import ru.glockapps.whereismymoney.common.models.currency.PriceFormatter
import ru.glockapps.whereismymoney.model.database.entities.Category
import ru.glockapps.whereismymoney.model.database.entities.Settings
import ru.glockapps.whereismymoney.model.enums.category.CategoryType
import java.time.LocalDate

data class StatisticsState(
    /** Categories (both types) with non-zero amount for the selected month, biggest first */
    val categoriesAndAmounts: List<Pair<Category, Double>> = emptyList(),
    val settings: Settings = Settings(1, false, PriceFormatter.DEFAULT_CURRENCY),
    val selectedMonth: LocalDate = LocalDate.now().withDayOfMonth(1),
    val categoryType: CategoryType = CategoryType.EXPENSE,
) {
    /** Categories of the currently selected [categoryType] */
    val shownCategoriesAndAmounts: List<Pair<Category, Double>>
        get() = categoriesAndAmounts.filter { it.first.type == categoryType }

    val total: Double
        get() = shownCategoriesAndAmounts.sumOf { it.second }
}
