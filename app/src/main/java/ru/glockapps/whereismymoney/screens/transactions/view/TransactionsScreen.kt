package ru.glockapps.whereismymoney.screens.transactions.view

import android.annotation.SuppressLint
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import ru.glockapps.whereismymoney.common.composable.BasicToolbar
import ru.glockapps.whereismymoney.common.composable.DateRangePickerDialog
import ru.glockapps.whereismymoney.common.composable.FilterMenu
import ru.glockapps.whereismymoney.common.composable.RemoveConfirmationDialog
import ru.glockapps.whereismymoney.common.ext.isNegative
import ru.glockapps.whereismymoney.common.ext.toTransferRateString
import ru.glockapps.whereismymoney.common.ext.withoutForbiddenChars
import ru.glockapps.whereismymoney.common.models.currency.PriceFormatter
import ru.glockapps.whereismymoney.common.models.currency.PriceFormatter.DEFAULT_CURRENCY
import ru.glockapps.whereismymoney.common.models.date.DateConverter.formatShortDate
import ru.glockapps.whereismymoney.common.models.date.DateConverter.formatShortTime
import ru.glockapps.whereismymoney.common.models.date.DateConverter.formatToMonthAndYear
import ru.glockapps.whereismymoney.common.theme.DarkGreen
import ru.glockapps.whereismymoney.common.theme.Gold
import ru.glockapps.whereismymoney.common.theme.Typography
import ru.glockapps.whereismymoney.common.theme.WhereIsMyMoneyTheme
import ru.glockapps.whereismymoney.common.ui.Constants.DEFAULT_MAX_TEXT_FIELD_LENGTH
import ru.glockapps.whereismymoney.main.RoutingNames
import ru.glockapps.whereismymoney.main.getResourceId
import ru.glockapps.whereismymoney.main.getStringResourceId
import ru.glockapps.whereismymoney.main.navigateOnce
import ru.glockapps.whereismymoney.model.database.entities.Account
import ru.glockapps.whereismymoney.model.database.entities.Category
import ru.glockapps.whereismymoney.model.database.entities.Transaction
import ru.glockapps.whereismymoney.model.database.entities.transferRate
import ru.glockapps.whereismymoney.model.defaults.AccountIcons.DEFAULT_ACCOUNT_ICON_NAME
import ru.glockapps.whereismymoney.model.defaults.ExpenseIcons.DEFAULT_EXPENSE_ICON_NAME
import ru.glockapps.whereismymoney.model.defaults.IncomeIcons.DEFAULT_INCOME_ICON_NAME
import ru.glockapps.whereismymoney.model.enums.category.CategoryType
import ru.glockapps.whereismymoney.model.enums.transaction.TransactionType
import ru.glockapps.whereismymoney.screens.statistics.CategoryBreakdownChart
import java.math.BigDecimal
import java.time.LocalDate
import ru.glockapps.whereismymoney.R.drawable as AppIcon
import ru.glockapps.whereismymoney.R.string as AppText

@Composable
@ExperimentalMaterial3Api
fun TransactionsScreen(
    navController: NavController,
    accountId: Int? = null,
    categoryId: Int? = null,
    dateFrom: LocalDate? = null,
    dateTo: LocalDate? = null,
    accountIds: Set<Int> = emptySet(),
    viewModel: TransactionsViewModel = hiltViewModel(),
    showSubcategoryChart: Boolean = false,
) {
    LaunchedEffect(viewModel) {
        viewModel.initialize(accountId, categoryId, dateFrom, dateTo, accountIds)
    }

    val screenState = remember(viewModel, showSubcategoryChart, categoryId) {
        if (showSubcategoryChart && categoryId != null) {
            viewModel.stateWithSubcategoryBreakdown(categoryId)
        } else {
            viewModel.state
        }
    }
    val state by screenState.collectAsState(initial = viewModel.state.value)
    val navigateTo = { route: RoutingNames -> navController.navigateOnce(route) }
    TransactionsScreenContent(state, viewModel::onEvent, navigateTo)
}

@SuppressLint("UnusedMaterial3ScaffoldPaddingParameter", "DiscouragedApi")
@Composable
@ExperimentalMaterial3Api
fun TransactionsScreenContent(
    state: TransactionsState,
    onEvent: (TransactionEvent) -> Unit,
    navigateTo: (RoutingNames) -> Unit,
) {
    val subcategoryBreakdown = state.subcategoryBreakdown

    fun openCategoryTransactions(categoryId: Int) {
        val accountIds = if (state.excludedAccountIds.isEmpty()) {
            emptyList()
        } else {
            state.selectedFilterAccountIds.toList()
        }
        val period = state.period
        val route = if (period == null) {
            RoutingNames.CategoryTransactionsScreen(categoryId, accountIds)
        } else {
            RoutingNames.CategoryPeriodTransactionsScreen(
                categoryId = categoryId,
                dateFromEpochDay = period.first.toEpochDay(),
                dateToEpochDay = period.second.toEpochDay(),
                accountIds = accountIds,
            )
        }
        navigateTo(route)
    }

    val listState = rememberLazyListState()
    val focusManager = LocalFocusManager.current
    var searchVisible by rememberSaveable { mutableStateOf(state.searchQuery.isNotEmpty()) }
    var choosingPeriod by rememberSaveable { mutableStateOf(false) }
    // Read inside the nested scroll callbacks, so the connection itself doesn't need to be recreated
    val currentSearchQuery by rememberUpdatedState(state.searchQuery)

    val searchNestedScrollConnection = remember(listState) {
        object : NestedScrollConnection {
            // Swipe up while the list is at the top -> hide the search field
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                val listAtTop = listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0
                if (source == NestedScrollSource.UserInput && available.y < 0 && listAtTop &&
                    searchVisible && currentSearchQuery.isEmpty()
                ) {
                    searchVisible = false
                    focusManager.clearFocus()
                }
                return Offset.Zero
            }

            // Swipe down that the list couldn't consume (it is already at the top) -> show the search field
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && available.y > 0 && !searchVisible) {
                    searchVisible = true
                }
                return Offset.Zero
            }
        }
    }

    Scaffold {
        Column(modifier = Modifier.fillMaxSize()) {
            BasicToolbar(
                title = if (subcategoryBreakdown == null) {
                    stringResource(AppText.transactions)
                } else {
                    stringResource(AppText.statistics)
                },
                actions = {
                    if (state.categoryFilterAvailable || state.accountFilterAvailable) {
                        FilterMenu(
                            categories = if (state.categoryFilterAvailable) state.filterCategories else emptyList(),
                            selectedCategoryIds = state.selectedFilterCategoryIds,
                            filterActive = state.filterActive,
                            onApply = { categoryIds, accountIds ->
                                onEvent(
                                    TransactionEvent.ApplyFilter(
                                        selectedCategoryIds = categoryIds.takeIf { state.categoryFilterAvailable }
                                            ?: state.selectedFilterCategoryIds,
                                        selectedAccountIds = accountIds.takeIf { state.accountFilterAvailable },
                                    ),
                                )
                            },
                            accounts = if (state.accountFilterAvailable) state.filterAccounts else emptyList(),
                            selectedAccountIds = state.selectedFilterAccountIds,
                        )
                    }
                    IconButton(onClick = { choosingPeriod = true }) {
                        Icon(
                            painter = painterResource(AppIcon.ic_btn_calendar),
                            contentDescription = stringResource(AppText.chooseDatePeriod),
                            modifier = Modifier.size(28.dp),
                            // Highlighted like the filter when transactions are limited to a period
                            tint = if (state.period == null) colorScheme.primary else Gold,
                        )
                    }
                },
            )

            if (choosingPeriod) {
                DateRangePickerDialog(
                    initialStart = state.period?.first,
                    initialEnd = state.period?.second,
                    onConfirm = { start, end ->
                        onEvent(TransactionEvent.SetPeriod(start, end))
                        choosingPeriod = false
                    },
                    onDismiss = { choosingPeriod = false },
                    // Back to all time
                    onClear = if (state.period == null) {
                        null
                    } else {
                        {
                            onEvent(TransactionEvent.ClearPeriod)
                            choosingPeriod = false
                        }
                    },
                )
            }

            AnimatedVisibility(
                visible = searchVisible,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                TransactionsSearchField(
                    query = state.searchQuery,
                    onQueryChange = { onEvent(TransactionEvent.SetSearchQuery(it)) },
                )
            }

            LazyColumn(
                state = listState,
                verticalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .nestedScroll(searchNestedScrollConnection),
            ) {
                if (subcategoryBreakdown != null) {
                    item(key = "subcategory_chart") {
                        if (subcategoryBreakdown.amounts.isEmpty()) {
                            Text(
                                text = stringResource(AppText.statistics_no_subcategory_amounts),
                                modifier = Modifier.fillMaxWidth().padding(24.dp),
                                style = Typography.bodyLarge,
                                textAlign = TextAlign.Center,
                            )
                        } else {
                            CategoryBreakdownChart(
                                categoriesAndAmounts = subcategoryBreakdown.amounts,
                                categoryType = subcategoryBreakdown.category.type,
                                title = subcategoryBreakdown.category.name,
                                currencySymbol = subcategoryBreakdown.currency.symbol,
                                modifier = Modifier.fillMaxWidth(),
                                onOpenTransactions = { openCategoryTransactions(it.id) },
                            )
                        }
                    }
                    item(key = "category_transactions") {
                        Box(Modifier.fillMaxWidth().padding(8.dp), contentAlignment = Alignment.Center) {
                            TextButton(onClick = { openCategoryTransactions(subcategoryBreakdown.category.id) }) {
                                Text(stringResource(AppText.statistics_all_category_transactions))
                            }
                        }
                    }
                } else {
                    val groupedTransactions = state.groupedTransactions.toList()
                    groupedTransactions.forEach { (date, transactions) ->
                        item {
                            Row(modifier = Modifier.padding(horizontal = 4.dp)) {
                                val groupTitle = formatToMonthAndYear(date)
                                Text(text = groupTitle, style = Typography.titleMedium)
                            }
                        }

                        items(items = transactions) { transaction ->
                            Row(modifier = Modifier.padding(4.dp)) {
                                when (transaction.type) {
                                    TransactionType.EXPENSE, TransactionType.INCOME, TransactionType.REFUND -> {
                                        TransactionWithCategoryCard(transaction, state, onEvent)
                                    }

                                    TransactionType.TRANSFER -> {
                                        TransferCard(transaction, state, onEvent)
                                    }

                                    TransactionType.CORRECTION -> {
                                        CorrectionCard(transaction, state, onEvent)
                                    }
                                }

                                if (state.showingContextMenu && state.selectedTransaction?.id == transaction.id) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                        TransactionContextMenu(state, onEvent, navigateTo)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (state.removingTransaction) {
        RemoveConfirmationDialog(
            title = stringResource(AppText.transactions_remove_title),
            description = stringResource(AppText.transactions_remove_description),
            onDismissRequest = {
                onEvent(TransactionEvent.RemoveTransactionCancelled)
            },
            onConfirmation = {
                state.selectedTransaction?.let { transaction ->
                    onEvent(TransactionEvent.RemoveTransactionConfirmed(transaction))
                }
            },
            timer = 0,
        )
    }
}

@Composable
fun TransactionsSearchField(query: String, onQueryChange: (String) -> Unit) {
    OutlinedTextField(
        value = query,
        onValueChange = { onQueryChange(it.withoutForbiddenChars().take(DEFAULT_MAX_TEXT_FIELD_LENGTH)) },
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 4.dp),
        singleLine = true,
        placeholder = { Text(stringResource(AppText.transactions_search_hint), style = Typography.bodyLarge) },
        leadingIcon = { Icon(painterResource(AppIcon.ic_btn_search), contentDescription = null) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(
                        painterResource(AppIcon.ic_btn_clear),
                        contentDescription = stringResource(AppText.transactions_search_clear),
                    )
                }
            }
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
    )
}

@Composable
fun TransactionWithCategoryCard(
    transaction: Transaction,
    state: TransactionsState,
    onEvent: (TransactionEvent) -> Unit,
) {
    Card(
        colors = CardDefaults.elevatedCardColors(),
        modifier = Modifier.combinedClickable(
            onClick = {},
            onLongClick = {
                onEvent(TransactionEvent.OpenTransactionContextMenu(transaction))
            },
        ),
    ) {
        Row(
            modifier = Modifier.padding(4.dp),
        ) {
            val account = state.getAccount(transaction.accountId)
            val category = state.getCategory(transaction.categoryId ?: 0)
            Column(
                modifier = Modifier
                    .fillMaxWidth(0.15f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val iconName = when (transaction.type) {
                    TransactionType.TRANSFER, TransactionType.CORRECTION ->
                        state.getAccount(transaction.accountId).iconName.ifEmpty { DEFAULT_ACCOUNT_ICON_NAME }

                    else -> category.iconName.ifEmpty {
                        if (category.type ==
                            CategoryType.EXPENSE
                        ) {
                            DEFAULT_EXPENSE_ICON_NAME
                        } else {
                            DEFAULT_INCOME_ICON_NAME
                        }
                    }
                }
                val tintColor = category.color

                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(tintColor),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(getResourceId(iconName)),
                        contentDescription = "",
                        modifier = Modifier.size(36.dp),
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth(0.6f)
                    .fillMaxHeight(),
            ) {
                Text(text = category.name, style = Typography.titleMedium, modifier = Modifier.fillMaxWidth())
                Text(text = account.name, style = Typography.titleSmall, modifier = Modifier.fillMaxWidth())

                val date = formatShortDate(transaction.creationDate)
                val time = formatShortTime(transaction.creationTime)
                val timeText = "$date $time"
                Text(text = timeText, style = Typography.bodySmall)

                if (transaction.comment.isNotEmpty()) {
                    Text(text = transaction.comment, style = Typography.bodySmall, maxLines = 5)
                }
            }

            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.Center,
            ) {
                val color = if (transaction.type == TransactionType.EXPENSE) Color.Red else DarkGreen
                val price = PriceFormatter.formatPrice(transaction.sourceAmount, transaction.sourceCurrency.symbol)
                Text(price, color = color, maxLines = 2)

                val resourceId = getStringResourceId(transaction.type.name)
                val typeText = stringResource(resourceId)
                Text(text = typeText, style = Typography.bodySmall)
            }
        }
    }
}

@Composable
fun TransferCard(transaction: Transaction, state: TransactionsState, onEvent: (TransactionEvent) -> Unit) {
    Card(
        colors = CardDefaults.elevatedCardColors(),
        modifier = Modifier.combinedClickable(
            onClick = {},
            onLongClick = {
                onEvent(TransactionEvent.OpenTransactionContextMenu(transaction))
            },
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp),
        ) {
            val sourceAccount = state.getAccount(transaction.accountId)
            val targetAccount = state.getAccount(transaction.targetAccountId ?: 0)

            Column(
                modifier = Modifier
                    .fillMaxWidth(0.15f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val iconName = sourceAccount.iconName.ifEmpty { DEFAULT_ACCOUNT_ICON_NAME }
                val tintColor = sourceAccount.color

                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(tintColor),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(getResourceId(iconName)),
                        contentDescription = "",
                        modifier = Modifier.size(36.dp),
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth(0.6f)
                    .fillMaxHeight(),
            ) {
                Text(
                    text = "${sourceAccount.name} ->",
                    style = Typography.titleMedium,
                    modifier = Modifier.fillMaxWidth(),
                )

                Text(
                    text = targetAccount.name,
                    style = Typography.titleMedium,
                    modifier = Modifier.fillMaxWidth(),
                )

                val date = formatShortDate(transaction.creationDate)
                val time = formatShortTime(transaction.creationTime)
                val timeText = "$date $time"
                Text(text = timeText, style = Typography.bodySmall)

                transaction.transferRate()?.let { rate ->
                    Text(
                        text = stringResource(
                            AppText.transfer_rate,
                            transaction.sourceCurrency.currencyCode,
                            rate.toTransferRateString(),
                            transaction.targetCurrency.currencyCode,
                        ),
                        style = Typography.bodySmall,
                    )
                }

                if (transaction.comment.isNotEmpty()) {
                    Text(text = transaction.comment, style = Typography.bodySmall, maxLines = 5)
                }
            }
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.Center,
            ) {
                val sourceAmount =
                    PriceFormatter.formatPrice(transaction.sourceAmount, transaction.sourceCurrency.symbol)
                Text(sourceAmount)

                if (transaction.sourceCurrency != transaction.targetCurrency) {
                    val targetAmount =
                        PriceFormatter.formatPrice(
                            transaction.targetAmount ?: BigDecimal.ZERO,
                            transaction.targetCurrency.symbol,
                        )
                    Text(targetAmount, maxLines = 2)
                }

                val resourceId = getStringResourceId(transaction.type.name)
                val typeText = stringResource(resourceId)
                Text(text = typeText, style = Typography.bodySmall)
            }
        }
    }
}

@Composable
fun CorrectionCard(transaction: Transaction, state: TransactionsState, onEvent: (TransactionEvent) -> Unit) {
    Card(
        colors = CardDefaults.elevatedCardColors(),
        modifier = Modifier.combinedClickable(
            onClick = {},
            onLongClick = {
                onEvent(TransactionEvent.OpenTransactionContextMenu(transaction))
            },
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp),
        ) {
            val account = state.getAccount(transaction.accountId)

            Column(
                modifier = Modifier
                    .fillMaxWidth(0.15f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val iconName = account.iconName.ifEmpty { DEFAULT_ACCOUNT_ICON_NAME }
                val tintColor = account.color

                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(tintColor),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(getResourceId(iconName)),
                        contentDescription = "",
                        modifier = Modifier.size(36.dp),
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth(0.6f)
                    .fillMaxHeight(),
            ) {
                Text(text = account.name, style = Typography.titleMedium, modifier = Modifier.fillMaxWidth())

                val date = formatShortDate(transaction.creationDate)
                val time = formatShortTime(transaction.creationTime)
                val timeText = "$date $time"
                Text(text = timeText, style = Typography.bodySmall)

                if (transaction.comment.isNotEmpty()) {
                    Text(text = transaction.comment, style = Typography.bodySmall, maxLines = 5)
                }
            }
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.Center,
            ) {
                val color = if (transaction.sourceAmount.isNegative()) Color.Red else DarkGreen
                val priceFormatted =
                    PriceFormatter.formatPrice(transaction.sourceAmount, transaction.sourceCurrency.symbol)
                Text(priceFormatted, color = color, maxLines = 2)

                val resourceId = getStringResourceId(transaction.type.name)
                val typeText = stringResource(resourceId)
                Text(text = typeText, style = Typography.bodySmall)
            }
        }
    }
}

@Composable
fun TransactionContextMenu(
    state: TransactionsState,
    onEvent: (TransactionEvent) -> Unit,
    navigateTo: (RoutingNames) -> Unit,
) {
    DropdownMenu(
        expanded = state.showingContextMenu,
        onDismissRequest = { onEvent(TransactionEvent.CloseTransactionContextMenu) },
    ) {
        state.selectedTransaction?.let { selectedTransaction ->
            DropdownMenuItem(
                text = {
                    Text(
                        stringResource(AppText.accounts_context_menu_edit),
                        style = Typography.labelLarge,
                    )
                },
                onClick = {
                    navigateTo(RoutingNames.EditTransaction(selectedTransaction.id))
                    onEvent(TransactionEvent.CloseTransactionContextMenu)
                },
            )
            if (selectedTransaction.type == TransactionType.EXPENSE) {
                DropdownMenuItem(
                    text = {
                        Text(
                            stringResource(AppText.transactions_context_menu_refund),
                            style = Typography.labelLarge,
                        )
                    },
                    onClick = {
                        navigateTo(RoutingNames.RefundTransaction(selectedTransaction.id))
                        onEvent(TransactionEvent.CloseTransactionContextMenu)
                    },
                )
            }
            DropdownMenuItem(
                text = {
                    Text(
                        stringResource(AppText.context_menu_remove),
                        style = Typography.labelLarge,
                        color = Color.Red,
                    )
                },
                onClick = {
                    onEvent(TransactionEvent.RemoveTransaction(selectedTransaction))
                },
            )
        }
    }
}

@Preview(showBackground = false)
@ExperimentalMaterial3Api
@Composable
fun TransactionsScreenPreview() {
    WhereIsMyMoneyTheme(darkTheme = false) {
        TransactionsScreenContent(
            state = TransactionsState(
                listOf(
                    Transaction(
                        categoryId = 1,
                        accountId = 1,
                        sourceAmount = BigDecimal("200"),
                        sourceCurrency = DEFAULT_CURRENCY,
                    ),
                    Transaction(
                        categoryId = 2,
                        accountId = 1,
                        sourceAmount = BigDecimal("2500000000"),
                        sourceCurrency = DEFAULT_CURRENCY,
                        type = TransactionType.INCOME,
                    ),
                    Transaction(
                        accountId = 1,
                        targetAccountId = 2,
                        sourceAmount = BigDecimal("250"),
                        sourceCurrency = DEFAULT_CURRENCY,
                        targetAmount = BigDecimal("250"),
                        targetCurrency = DEFAULT_CURRENCY,
                        type = TransactionType.TRANSFER,
                    ),
                ),
                accounts = listOf(
                    Account(id = 1, name = "Test Account 1"),
                    Account(id = 2, name = "Test Account 2"),
                ),
                categories = listOf(
                    Category(id = 1, name = "Expense category"),
                    Category(id = 2, name = "Income category"),
                ),
            ),
            onEvent = {},
            navigateTo = { },
        )
    }
}
