package ru.glockapps.whereismymoney.screens.categories

import ru.glockapps.whereismymoney.common.models.currency.PriceFormatter
import ru.glockapps.whereismymoney.model.database.entities.Category
import ru.glockapps.whereismymoney.model.database.entities.Settings
import ru.glockapps.whereismymoney.model.enums.category.CategoryType
import java.math.BigDecimal
import java.time.LocalDate

data class CategoriesState(
    val categoriesAndAmounts: Map<Category, BigDecimal> = emptyMap(),
    val archivedCategories: List<Category> = emptyList(),
    val settings: Settings = Settings(1, false, PriceFormatter.DEFAULT_CURRENCY),

    val editingMode: Boolean = false,
    val showingArchived: Boolean = false,
    val categoryType: CategoryType = CategoryType.EXPENSE,
    val selectedMonth: LocalDate = LocalDate.now().withDayOfMonth(1)
) {
    val incomeCategoriesAndAmounts: Map<Category, BigDecimal>
        get() = categoriesAndAmounts.filter { it.key.type == CategoryType.INCOME }

    val totalIncome: BigDecimal
        get() = incomeCategoriesAndAmounts.values.sumOf { it }

    val expenseCategoriesAndAmounts: Map<Category, BigDecimal>
        get() = categoriesAndAmounts.filter { it.key.type == CategoryType.EXPENSE }

    val totalExpenses: BigDecimal
        get() = expenseCategoriesAndAmounts.values.sumOf { it }

    val archivedIncomeCategories: List<Category>
        get() = archivedCategories.filter { it.type == CategoryType.INCOME }

    val archivedExpenseCategories: List<Category>
        get() = archivedCategories.filter { it.type == CategoryType.EXPENSE }

    val archivedCategoriesExist: Boolean
        get() = when (categoryType) {
            CategoryType.INCOME -> archivedIncomeCategories.isNotEmpty()
            CategoryType.EXPENSE -> archivedExpenseCategories.isNotEmpty()
        }
}
