package ru.glockapps.whereismymoney.screens.categories

import android.annotation.SuppressLint
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toColorLong
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import ru.glockapps.whereismymoney.common.composable.BasicToolbar
import ru.glockapps.whereismymoney.common.models.currency.PriceFormatter
import ru.glockapps.whereismymoney.common.models.date.DateConverter.formatToMonthAndYear
import ru.glockapps.whereismymoney.common.theme.Typography
import ru.glockapps.whereismymoney.common.theme.WhereIsMyMoneyTheme
import ru.glockapps.whereismymoney.main.RoutingNames
import ru.glockapps.whereismymoney.model.database.entities.AccountGroup
import ru.glockapps.whereismymoney.model.database.entities.Category
import ru.glockapps.whereismymoney.model.enums.category.CategoryType
import ru.glockapps.whereismymoney.model.enums.transaction.TransactionType
import ru.glockapps.whereismymoney.R.drawable as AppIcon
import ru.glockapps.whereismymoney.R.string as AppText

@Composable
@ExperimentalMaterial3Api
fun CategoriesScreen(navController: NavController, viewModel: CategoriesViewModel = hiltViewModel()) {
    val state: CategoriesState by viewModel.state.collectAsState()
    val navigateTo = { routingName: RoutingNames -> navController.navigate(routingName) }

    CategoriesScreenContent(state, viewModel::onEvent, navigateTo)
}

@SuppressLint("UnusedMaterial3ScaffoldPaddingParameter", "DiscouragedApi")
@Composable
@ExperimentalMaterial3Api
fun CategoriesScreenContent(
    state: CategoriesState,
    onEvent: (CategoriesEvent) -> Unit,
    navigateTo: (RoutingNames) -> Unit
) {
    Scaffold {
        Column(modifier = Modifier.fillMaxSize()) {
            Column {
                val titleName = when (state.categoryType) {
                    CategoryType.INCOME -> stringResource(AppText.incomes)
                    CategoryType.EXPENSE -> stringResource(AppText.expenses)
                }

                val amount = when (state.categoryType) {
                    CategoryType.INCOME -> state.totalIncome
                    CategoryType.EXPENSE -> state.totalExpenses
                }

                val amountFormatted = PriceFormatter.formatPrice(amount, state.settings.defaultCurrency.symbol)
                val title = "$titleName: $amountFormatted"

                BasicToolbar(title = title, actions = {
                    val iconId = when (state.categoryType) {
                        CategoryType.INCOME -> AppIcon.ic_btn_income
                        CategoryType.EXPENSE -> AppIcon.ic_btn_expense
                    }

                    IconButton(onClick = {
                        onEvent(CategoriesEvent.SwitchCategoryType)
                    }) {
                        Icon(painterResource(iconId), contentDescription = "", modifier = Modifier.size(30.dp))
                    }

                    IconButton(onClick = {
                        onEvent(CategoriesEvent.EnableDisableEditingMode)
                    }) {
                        val tintColor = when (state.editingMode) {
                            true -> colorScheme.surfaceContainerLowest
                            false -> colorScheme.primary
                        }
                        Icon(
                            painterResource(AppIcon.ic_btn_edit),
                            tint = tintColor,
                            contentDescription = "",
                            modifier = Modifier.size(30.dp)
                        )
                    }
                })

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(color = colorScheme.primaryContainer),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = {
                        onEvent(CategoriesEvent.PreviousMonth)
                    }) {
                        Icon(
                            painterResource(AppIcon.ic_btn_left),
                            contentDescription = "",
                            modifier = Modifier.size(30.dp),
                            tint = colorScheme.primary
                        )
                    }

                    val monthTitle = formatToMonthAndYear(state.selectedMonth)
                    Text(
                        text = monthTitle,
                        style = Typography.titleLarge,
                        color = colorScheme.primary
                    )

                    IconButton(onClick = {
                        onEvent(CategoriesEvent.NextMonth)
                    }) {
                        Icon(
                            painterResource(AppIcon.ic_btn_right),
                            contentDescription = "",
                            modifier = Modifier.size(30.dp),
                            tint = colorScheme.primary
                        )
                    }
                }

                val categoriesAndAmounts = when (state.categoryType) {
                    CategoryType.EXPENSE -> state.expenseCategoriesAndAmounts.entries.toList()
                    CategoryType.INCOME -> state.incomeCategoriesAndAmounts.entries.toList()
                }

                Column(
                    modifier = Modifier
                        .padding()
                        .verticalScroll(rememberScrollState())
                ) {
                    CategoriesAndAmountsGrid(
                        categoriesAndAmounts = categoriesAndAmounts,
                        editingMode = state.editingMode,
                        currencySymbol = state.settings.defaultCurrency.symbol,
                        categoryType = state.categoryType,
                        navigateTo = navigateTo,
                        onClickAction = { categoryId ->
                            val transactionType = when (state.categoryType) {
                                CategoryType.INCOME -> TransactionType.INCOME
                                else -> TransactionType.EXPENSE
                            }
                            navigateTo(RoutingNames.AddTransactionForCategoryScreen(categoryId, transactionType))
                        },
                        onLongClickAction = { categoryId ->
                            navigateTo(RoutingNames.CategoryTransactionsScreen(categoryId))
                        }
                    )

                    if (state.archivedCategoriesExist) {
                        Column {
                            val group = AccountGroup(0, stringResource(AppText.archive), Int.MAX_VALUE, false)

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(colorScheme.surfaceContainer)
                            ) {
                                Column {
                                    Row(
                                        modifier = Modifier
                                            .padding(8.dp)
                                            .clickable {
                                                onEvent(CategoriesEvent.HideShowArchived)
                                            },
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column {
                                            Text(
                                                text = group.name,
                                                style = Typography.titleMedium,
                                            )
                                        }
                                        Column(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalAlignment = Alignment.End
                                        ) {
                                            val icon = when (state.showingArchived) {
                                                true -> AppIcon.ic_btn_expand_down
                                                false -> AppIcon.ic_btn_expand_up
                                            }

                                            Icon(
                                                painter = painterResource(icon),
                                                contentDescription = "",
                                                modifier = Modifier
                                                    .size(32.dp),
                                                tint = colorScheme.primary,
                                            )
                                        }
                                    }

                                    if (state.showingArchived) {
                                        val categories = when (state.categoryType) {
                                            CategoryType.EXPENSE -> state.archivedExpenseCategories
                                            CategoryType.INCOME -> state.archivedIncomeCategories
                                        }

                                        CategoriesGrid(
                                            categories = categories,
                                            editingMode = state.editingMode,
                                            navigateTo = navigateTo,
                                            onSelectCategory = {
                                                // TODO: open add transaction screen
                                            },
                                            categoryType = state.categoryType
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Preview(showBackground = false)
@ExperimentalMaterial3Api
@Composable
fun TablesScreenPreview() {
    WhereIsMyMoneyTheme(darkTheme = false) {
        CategoriesScreenContent(
            state = CategoriesState(
                editingMode = true,
                categoriesAndAmounts = mapOf(
                    Category(
                        name = "Home",
                        position = 1,
                        iconName = "ic_exp_home",
                        colorLong = Color.Yellow.toColorLong()
                    ) to 0.0,
                    Category(
                        name = "Car",
                        position = 2,
                        iconName = "ic_exp_directions_car",
                        colorLong = Color.White.toColorLong()
                    ) to 200.0,
                    Category(
                        name = "Transport",
                        position = 3,
                        iconName = "ic_exp_directions_subway",
                        colorLong = Color.Red.toColorLong()
                    ) to 150.0,
                    Category(
                        name = "Food",
                        position = 4,
                        iconName = "ic_exp_grocery",
                        colorLong = Color.Gray.toColorLong()
                    ) to 587.0,
                    Category(
                        name = "Utilities",
                        position = 5,
                        iconName = "ic_exp_electrical_services",
                        colorLong = Color.DarkGray.toColorLong()
                    ) to 678.0,
                    Category(
                        name = "Restaurants",
                        position = 6,
                        iconName = "ic_exp_restaurant",
                        colorLong = Color.Magenta.toColorLong()
                    ) to 33.0,
                    Category(
                        name = "Travel",
                        position = 7,
                        iconName = "ic_exp_travel_luggage_and_bags",
                        colorLong = Color.Blue.toColorLong()
                    ) to 12.0,
                    Category(
                        name = "Pet",
                        position = 8,
                        iconName = "ic_exp_pets",
                        colorLong = Color.Green.toColorLong()
                    ) to 0.0,
                    Category(
                        name = "Education 1",
                        position = 8,
                        iconName = "ic_exp_school",
                        colorLong = Color.Green.toColorLong()
                    ) to 0.0,
                    Category(
                        name = "Travel 1",
                        position = 9,
                        iconName = "ic_exp_travel_luggage_and_bags",
                        colorLong = Color.Blue.toColorLong()
                    ) to 12.0,
                    Category(
                        name = "Pet 1",
                        position = 10,
                        iconName = "ic_exp_pets",
                        colorLong = Color.Green.toColorLong()
                    ) to 0.0,
                    Category(
                        name = "Education2 ",
                        position = 11,
                        iconName = "ic_exp_school",
                        colorLong = Color.Green.toColorLong()
                    ) to 0.0,
                    Category(
                        name = "Utilities 2",
                        position = 12,
                        iconName = "ic_exp_electrical_services",
                        colorLong = Color.DarkGray.toColorLong()
                    ) to 678.0,
                    Category(
                        name = "Restaurants 2",
                        position = 13,
                        iconName = "ic_exp_restaurant",
                        colorLong = Color.Magenta.toColorLong()
                    ) to 33.0,
                    Category(
                        name = "Travel 2",
                        position = 14,
                        iconName = "ic_exp_travel_luggage_and_bags",
                        colorLong = Color.Blue.toColorLong()
                    ) to 12.0,
                    Category(
                        name = "Pet 2",
                        position = 15,
                        iconName = "ic_exp_pets",
                        colorLong = Color.Green.toColorLong()
                    ) to 0.0,
                ),
                archivedCategories = listOf(
                    Category(
                        name = "Home",
                        position = 1,
                        iconName = "ic_exp_home",
                        colorLong = Color.Yellow.toColorLong()
                    ),
                    Category(
                        name = "Car",
                        position = 2,
                        iconName = "ic_exp_directions_car",
                        colorLong = Color.White.toColorLong()
                    ),
                    Category(
                        name = "Transport",
                        position = 3,
                        iconName = "ic_exp_directions_subway",
                        colorLong = Color.Red.toColorLong()
                    ),
                    Category(
                        name = "Transport old",
                        position = 4,
                        iconName = "ic_exp_directions_subway",
                        colorLong = Color.Red.toColorLong()
                    ),
                ),
                showingArchived = true,
            ),
            onEvent = {},
            navigateTo = {},
        )
    }
}
