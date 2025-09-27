package ru.glockapps.whereismymoney.screens.categories

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.fromColorLong
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ru.glockapps.cafemanager.common.models.currency.PriceCurrency
import ru.glockapps.whereismymoney.R.drawable as AppIcon
import ru.glockapps.whereismymoney.R.string as AppText
import ru.glockapps.whereismymoney.common.theme.Typography
import ru.glockapps.whereismymoney.main.RoutingNames
import ru.glockapps.whereismymoney.main.getResourceId
import ru.glockapps.whereismymoney.model.database.entities.Category
import ru.glockapps.whereismymoney.model.defaults.ExpenseIcons.DEFAULT_EXPENSE_ICON_NAME
import ru.glockapps.whereismymoney.model.defaults.IncomeIcons.DEFAULT_INCOME_ICON_NAME
import ru.glockapps.whereismymoney.model.enums.category.CategoryType
import kotlin.text.ifEmpty

@Composable
fun CategoriesAndAmountsGrid(
    categoriesAndAmounts: List<Map.Entry<Category, Double>>,
    editingMode: Boolean,
    currencySymbol: String,
    categoryType: CategoryType,
    navigateTo: (RoutingNames) -> Unit,
    onClickAction: () -> Unit,
) {
    LazyVerticalGrid(
        horizontalArrangement = Arrangement.Center,
        columns = GridCells.Adaptive(100.dp),
        modifier = Modifier
            .padding(4.dp)
            .heightIn(max = 10000.dp),
        userScrollEnabled = false
    ) {
        val categoriesAndAmountsSorted = categoriesAndAmounts.sortedBy { it.key.position }
        items(categoriesAndAmountsSorted) { categoryAndAmount ->
            val category = categoryAndAmount.key
            val amount = categoryAndAmount.value
            val color = when (category.colorLong) {
                0L -> Color.Unspecified
                else -> Color.fromColorLong(category.colorLong)
            }

            Column(
                modifier = Modifier.padding(4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = category.name,
                    style = Typography.bodyMedium,
                    overflow = TextOverflow.Ellipsis,
                    maxLines = 1,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(colorScheme.inversePrimary)
                        .clickable {
                            when (editingMode) {
                                true -> navigateTo(
                                    RoutingNames.EditCategoryScreen(
                                        categoryType = category.type,
                                        categoryId = category.id,
                                    )
                                )

                                false -> { onClickAction() } // TODO: open add transaction screen
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    val iconName = category.iconName.ifEmpty {
                        when (categoryType) {
                            CategoryType.EXPENSE -> DEFAULT_EXPENSE_ICON_NAME
                            CategoryType.INCOME -> DEFAULT_INCOME_ICON_NAME
                        }
                    }
                    Icon(
                        painter = painterResource(getResourceId(iconName)),
                        contentDescription = "",
                        modifier = Modifier.size(48.dp),
                        tint = color,
                    )
                }
                val expenseText = PriceCurrency.formatPrice(
                    amount,
                    currencySymbol
                )
                Text(
                    text = expenseText,
                    style = Typography.bodyMedium,
                    overflow = TextOverflow.Ellipsis,
                    maxLines = 1,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        if (editingMode) {
            item {
                Column(
                    modifier = Modifier.padding(4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = stringResource(AppText.expenses_add_category),
                        style = Typography.bodyMedium,
                        overflow = TextOverflow.Ellipsis,
                        maxLines = 1,
                        textAlign = TextAlign.Center
                    )
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(colorScheme.inversePrimary)
                            .clickable(
                                onClick = {
                                    val position = categoriesAndAmounts.size + 1
                                    navigateTo(
                                        RoutingNames.AddCategoryScreen(
                                            categoryType,
                                            position = position
                                        )
                                    )
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(AppIcon.ic_btn_plus),
                            contentDescription = "",
                            modifier = Modifier.size(48.dp),
                            tint = Color.Unspecified,
                        )
                    }
                }
            }
        }
    }
}
