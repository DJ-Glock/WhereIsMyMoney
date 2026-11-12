package ru.glockapps.whereismymoney.screens.statistics

import android.annotation.SuppressLint
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toColorLong
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import ir.ehsannarmani.compose_charts.PieChart
import ir.ehsannarmani.compose_charts.models.LabelHelperProperties
import ir.ehsannarmani.compose_charts.models.Pie
import ru.glockapps.whereismymoney.common.composable.BasicToolbar
import ru.glockapps.whereismymoney.common.composable.FilterMenu
import ru.glockapps.whereismymoney.common.composable.DateRangePickerDialog
import ru.glockapps.whereismymoney.common.composable.iconNameOrDefault
import ru.glockapps.whereismymoney.common.composable.PeriodSelector
import ru.glockapps.whereismymoney.common.models.currency.PriceFormatter
import ru.glockapps.whereismymoney.common.models.date.DateConverter.formatShortDate
import ru.glockapps.whereismymoney.common.models.date.DateConverter.formatToMonthAndYear
import ru.glockapps.whereismymoney.common.theme.Typography
import ru.glockapps.whereismymoney.common.theme.WhereIsMyMoneyTheme
import ru.glockapps.whereismymoney.main.RoutingNames
import ru.glockapps.whereismymoney.main.navigateOnce
import ru.glockapps.whereismymoney.main.getResourceId
import ru.glockapps.whereismymoney.model.database.entities.Category
import ru.glockapps.whereismymoney.model.enums.category.CategoryType
import java.util.Locale
import ru.glockapps.whereismymoney.R.drawable as AppIcon
import ru.glockapps.whereismymoney.R.string as AppText

/** Used for categories without own color, so that slices are still distinguishable */
private val FallbackSliceColors = listOf(
    Color(0xFF4E79A7), Color(0xFFF28E2B), Color(0xFFE15759), Color(0xFF76B7B2), Color(0xFF59A14F),
    Color(0xFFEDC948), Color(0xFFB07AA1), Color(0xFFFF9DA7), Color(0xFF9C755F), Color(0xFFBAB0AC),
)

private val ChartSize = 260.dp
private val RingWidth = 44.dp

/** Tappable area in the middle of the donut (switches expenses / incomes) */
private val CenterSize = ChartSize - RingWidth * 2 - 8.dp

@Composable
@ExperimentalMaterial3Api
fun StatisticsScreen(navController: NavController, viewModel: StatisticsViewModel = hiltViewModel()) {
    val state: StatisticsState by viewModel.state.collectAsState()
    val navigateTo = { routingName: RoutingNames -> navController.navigateOnce(routingName) }

    StatisticsScreenContent(state, viewModel::onEvent, navigateTo)
}

@SuppressLint("UnusedMaterial3ScaffoldPaddingParameter")
@Composable
@ExperimentalMaterial3Api
fun StatisticsScreenContent(
    state: StatisticsState,
    onEvent: (StatisticsEvent) -> Unit,
    navigateTo: (RoutingNames) -> Unit,
) {
    val currencySymbol = state.settings.defaultCurrency.symbol
    val categoriesAndAmounts = state.shownCategoriesAndAmounts
    val total = state.total

    val typeName = when (state.categoryType) {
        CategoryType.EXPENSE -> stringResource(AppText.expenses)
        CategoryType.INCOME -> stringResource(AppText.incomes)
    }

    var choosingCustomPeriod by rememberSaveable { mutableStateOf(false) }

    Scaffold {
        Column(modifier = Modifier.fillMaxSize()) {
            BasicToolbar(
                title = "$typeName: ${PriceFormatter.formatPrice(total, currencySymbol)}",
                actions = {
                    FilterMenu(
                        categories = state.filterCategories,
                        selectedCategoryIds = state.selectedFilterCategoryIds,
                        filterActive = state.filterActive,
                        onApply = { categoryIds, accountIds ->
                            onEvent(StatisticsEvent.ApplyFilter(categoryIds, accountIds))
                        },
                        accounts = state.accounts,
                        selectedAccountIds = state.selectedFilterAccountIds,
                    )
                    PeriodTypeMenu(
                        periodType = state.periodType,
                        onSelect = { type ->
                            if (type == StatisticsPeriodType.CUSTOM) {
                                choosingCustomPeriod = true
                            } else {
                                onEvent(StatisticsEvent.SetPeriodType(type))
                            }
                        },
                    )
                },
            )

            PeriodSelector(
                title = when (state.periodType) {
                    StatisticsPeriodType.MONTHLY -> formatToMonthAndYear(state.selectedMonth)
                    StatisticsPeriodType.YEARLY -> state.selectedMonth.year.toString()
                    StatisticsPeriodType.CUSTOM ->
                        "${formatShortDate(state.periodStart)} – ${formatShortDate(state.periodEnd)}"
                },
                onPrevious = { onEvent(StatisticsEvent.PreviousPeriod) },
                onNext = { onEvent(StatisticsEvent.NextPeriod) },
            )

            if (choosingCustomPeriod) {
                DateRangePickerDialog(
                    initialStart = state.periodStart,
                    initialEnd = state.periodEnd,
                    onConfirm = { start, end ->
                        onEvent(StatisticsEvent.SetCustomPeriod(start, end))
                        choosingCustomPeriod = false
                    },
                    onDismiss = { choosingCustomPeriod = false },
                )
            }

            // selection is reset when user switches period or category type
            var selectedIndex: Int? by remember(state.periodStart, state.periodEnd, state.categoryType) {
                mutableStateOf(null)
            }
            val toggleSelection = { index: Int -> selectedIndex = if (selectedIndex == index) null else index }

            val colors = categoriesAndAmounts.mapIndexed { index, (category, _) -> category.sliceColor(index) }
            val pies = when {
                // Empty gray ring, so that center (and switching to the other type) is still available
                categoriesAndAmounts.isEmpty() -> listOf(Pie(data = 1.0, color = colorScheme.surfaceContainerHigh))

                else -> categoriesAndAmounts.mapIndexed { index, (category, amount) ->
                    Pie(
                        label = category.name,
                        data = amount,
                        color = colors[index],
                        selected = index == selectedIndex,
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .padding(24.dp)
                        .size(ChartSize),
                    contentAlignment = Alignment.Center,
                ) {
                    PieChart(
                        modifier = Modifier.fillMaxSize(),
                        data = pies,
                        onPieClick = { pie ->
                            if (categoriesAndAmounts.isNotEmpty()) toggleSelection(pies.indexOf(pie))
                        },
                        selectedScale = 1.1f,
                        spaceDegree = if (pies.size > 1) 1.5f else 0f,
                        style = Pie.Style.Stroke(width = RingWidth),
                        // Categories are listed below the chart, the built-in legend is not needed
                        labelHelperProperties = LabelHelperProperties(enabled = false),
                    )

                    val selected = selectedIndex?.let { categoriesAndAmounts.getOrNull(it) }
                    ChartCenter(
                        categoryType = state.categoryType,
                        title = when {
                            selected != null -> selected.first.name

                            categoriesAndAmounts.isEmpty() -> stringResource(
                                when (state.categoryType) {
                                    CategoryType.EXPENSE -> AppText.statistics_no_expenses
                                    CategoryType.INCOME -> AppText.statistics_no_incomes
                                },
                            )

                            else -> typeName
                        },
                        amountText = PriceFormatter.formatPrice(selected?.second ?: total, currencySymbol),
                        percentText = selected?.let { formatPercent(it.second, total) },
                        onClick = { onEvent(StatisticsEvent.SwitchCategoryType) },
                    )
                }

                categoriesAndAmounts.forEachIndexed { index, (category, amount) ->
                    LegendRow(
                        category = category,
                        color = colors[index],
                        amountText = PriceFormatter.formatPrice(amount, currencySymbol),
                        percentText = formatPercent(amount, total),
                        selected = index == selectedIndex,
                        onClick = { toggleSelection(index) },
                        onOpenTransactions = {
                            navigateTo(
                                RoutingNames.CategoryPeriodTransactionsScreen(
                                    categoryId = category.id,
                                    dateFromEpochDay = state.periodStart.toEpochDay(),
                                    dateToEpochDay = state.periodEnd.toEpochDay(),
                                    accountIds = if (state.excludedAccountIds.isEmpty()) {
                                        emptyList()
                                    } else {
                                        state.selectedFilterAccountIds.toList()
                                    },
                                ),
                            )
                        },
                    )
                }
            }
        }
    }
}

/** Calendar button in the toolbar with a dropdown to choose monthly / yearly statistics */
@Composable
private fun PeriodTypeMenu(periodType: StatisticsPeriodType, onSelect: (StatisticsPeriodType) -> Unit) {
    var expanded by remember { mutableStateOf(false) }

    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(
                painter = painterResource(AppIcon.ic_btn_calendar),
                contentDescription = "",
                modifier = Modifier.size(30.dp),
            )
        }

        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            StatisticsPeriodType.entries.forEach { type ->
                DropdownMenuItem(
                    text = { Text(stringResource(type.titleRes)) },
                    leadingIcon = { RadioButton(selected = type == periodType, onClick = null) },
                    onClick = {
                        expanded = false
                        onSelect(type)
                    },
                )
            }
        }
    }
}

/** Middle of the donut: icon of the current type, selected category or total. Tap switches the type. */
@Composable
private fun ChartCenter(
    categoryType: CategoryType,
    title: String,
    amountText: String,
    percentText: String?,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .size(CenterSize)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            painter = painterResource(
                when (categoryType) {
                    CategoryType.EXPENSE -> AppIcon.ic_btn_expense
                    CategoryType.INCOME -> AppIcon.ic_btn_income
                },
            ),
            contentDescription = "",
            modifier = Modifier.size(24.dp),
            tint = colorScheme.primary,
        )
        Text(
            text = title,
            style = Typography.titleMedium,
            color = colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = amountText,
            style = Typography.titleLarge,
            color = colorScheme.primary,
            textAlign = TextAlign.Center,
        )
        if (percentText != null) {
            Text(
                text = percentText,
                style = Typography.bodyMedium,
                color = colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun LegendRow(
    category: Category,
    color: Color,
    amountText: String,
    percentText: String,
    selected: Boolean,
    onClick: () -> Unit,
    onOpenTransactions: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (selected) colorScheme.surfaceContainerHigh else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(color),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(getResourceId(category.iconNameOrDefault())),
                contentDescription = "",
                modifier = Modifier.size(26.dp),
            )
        }
        Text(
            text = category.name,
            style = Typography.bodyLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Column(horizontalAlignment = Alignment.End) {
            Text(text = amountText, style = Typography.bodyLarge)
            Text(text = percentText, style = Typography.bodySmall, color = colorScheme.onSurfaceVariant)
        }
        IconButton(onClick = onOpenTransactions) {
            Icon(
                painter = painterResource(AppIcon.ic_btn_right),
                contentDescription = "",
                modifier = Modifier.size(24.dp),
                tint = colorScheme.primary,
            )
        }
    }
    Spacer(Modifier.size(2.dp))
}

private fun Category.sliceColor(index: Int): Color = when (colorLong) {
    0L -> FallbackSliceColors[index % FallbackSliceColors.size]
    else -> color
}

private fun formatPercent(amount: Double, total: Double): String =
    if (total == 0.0) "0%" else String.format(Locale.getDefault(), "%.1f%%", amount / total * 100)

@Preview(showBackground = true)
@ExperimentalMaterial3Api
@Composable
fun StatisticsScreenPreview() {
    WhereIsMyMoneyTheme(darkTheme = false) {
        StatisticsScreenContent(
            state = StatisticsState(
                categoriesAndAmounts = listOf(
                    Category(name = "Food", iconName = "ic_exp_grocery", colorLong = Color.Gray.toColorLong()) to 587.0,
                    Category(name = "Utilities", iconName = "ic_exp_electrical_services") to 678.0,
                    Category(
                        name = "Car",
                        iconName = "ic_exp_directions_car",
                        colorLong = Color.Red.toColorLong(),
                    ) to 200.0,
                    Category(name = "Restaurants", iconName = "ic_exp_restaurant") to 33.0,
                    Category(name = "Salary", type = CategoryType.INCOME) to 3000.0,
                ).sortedByDescending { it.second },
            ),
            onEvent = {},
            navigateTo = {},
        )
    }
}
