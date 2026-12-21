package ru.glockapps.whereismymoney.screens.scheduled

import android.annotation.SuppressLint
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.navigation.NavController
import ru.glockapps.whereismymoney.common.composable.BasicToolbar
import ru.glockapps.whereismymoney.common.composable.RemoveConfirmationDialog
import ru.glockapps.whereismymoney.common.composable.formatShortDate
import ru.glockapps.whereismymoney.common.composable.unitLabel
import ru.glockapps.whereismymoney.common.ext.isNegative
import ru.glockapps.whereismymoney.common.models.currency.PriceFormatter
import ru.glockapps.whereismymoney.common.models.currency.PriceFormatter.DEFAULT_CURRENCY
import ru.glockapps.whereismymoney.common.theme.DarkGreen
import ru.glockapps.whereismymoney.common.theme.Typography
import ru.glockapps.whereismymoney.common.theme.WhereIsMyMoneyTheme
import ru.glockapps.whereismymoney.main.RoutingNames
import ru.glockapps.whereismymoney.main.getResourceId
import ru.glockapps.whereismymoney.main.getStringResourceId
import ru.glockapps.whereismymoney.main.navigateOnce
import ru.glockapps.whereismymoney.model.database.entities.Account
import ru.glockapps.whereismymoney.model.database.entities.Category
import ru.glockapps.whereismymoney.model.database.entities.ScheduledTransaction
import ru.glockapps.whereismymoney.model.database.entities.isLastOccurrence
import ru.glockapps.whereismymoney.model.defaults.AccountIcons.DEFAULT_ACCOUNT_ICON_NAME
import ru.glockapps.whereismymoney.model.defaults.ExpenseIcons.DEFAULT_EXPENSE_ICON_NAME
import ru.glockapps.whereismymoney.model.defaults.IncomeIcons.DEFAULT_INCOME_ICON_NAME
import ru.glockapps.whereismymoney.model.enums.category.CategoryType
import ru.glockapps.whereismymoney.model.enums.settings.ScheduledViewMode
import ru.glockapps.whereismymoney.model.enums.transaction.TransactionType
import java.math.BigDecimal
import java.time.LocalDate
import ru.glockapps.whereismymoney.R.drawable as AppIcon
import ru.glockapps.whereismymoney.R.string as AppText

@Composable
@ExperimentalMaterial3Api
fun ScheduledScreen(navController: NavController, viewModel: ScheduledViewModel = hiltViewModel()) {
    val state: ScheduledState by viewModel.state.collectAsState()
    val navigateTo = { routingName: RoutingNames -> navController.navigateOnce(routingName) }

    LifecycleResumeEffect(Unit) {
        viewModel.onEvent(ScheduledEvent.RefreshDate)
        onPauseOrDispose { }
    }

    ScheduledScreenContent(state, viewModel::onEvent, navigateTo)
}

@SuppressLint("UnusedMaterial3ScaffoldPaddingParameter", "DiscouragedApi")
@Composable
@ExperimentalMaterial3Api
fun ScheduledScreenContent(
    state: ScheduledState,
    onEvent: (ScheduledEvent) -> Unit,
    navigateTo: (RoutingNames) -> Unit,
) {
    Scaffold {
        Column(modifier = Modifier.fillMaxSize()) {
            BasicToolbar(
                title = AppText.scheduled_transactions_full,
                actions = {
                    IconButton(onClick = { onEvent(ScheduledEvent.SwitchViewMode) }) {
                        val (icon, description) = when (state.viewMode) {
                            ScheduledViewMode.LIST -> AppIcon.ic_btn_scheduled to AppText.scheduled_show_calendar
                            ScheduledViewMode.CALENDAR -> AppIcon.ic_btn_list to AppText.scheduled_show_list
                        }
                        Icon(
                            painter = painterResource(icon),
                            contentDescription = stringResource(description),
                            modifier = Modifier.size(28.dp),
                        )
                    }
                },
            )

            when (state.viewMode) {
                ScheduledViewMode.LIST -> ScheduledList(state, onEvent, navigateTo)
                ScheduledViewMode.CALENDAR -> ScheduledCalendar(state, onEvent, navigateTo)
            }
        }
    }

    if (state.removingTransaction) {
        RemoveConfirmationDialog(
            title = stringResource(AppText.scheduled_remove_title),
            description = stringResource(AppText.scheduled_remove_description),
            onDismissRequest = {
                onEvent(ScheduledEvent.RemoveTransactionCancelled)
            },
            onConfirmation = {
                state.selectedTransaction?.let { transaction ->
                    onEvent(ScheduledEvent.RemoveTransactionConfirmed(transaction))
                }
            },
            timer = 0,
        )
    }
}

@Composable
private fun ScheduledList(
    state: ScheduledState,
    onEvent: (ScheduledEvent) -> Unit,
    navigateTo: (RoutingNames) -> Unit,
) {
    LazyColumn(verticalArrangement = Arrangement.SpaceBetween) {
        val groupedTransactions = state.transactionsGrouped.toList()
        groupedTransactions.forEach { (groupName, transactions) ->
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(getStringResourceId(groupName.name)),
                        style = Typography.titleMedium,
                    )

                    val total = state.sumUp(transactions)
                    Text(
                        text = PriceFormatter.formatPrice(total, state.settings.defaultCurrency.symbol),
                        style = Typography.titleMedium,
                        color = if (total.isNegative()) Color.Red else DarkGreen,
                    )
                }
            }

            items(items = transactions) { transaction ->
                ScheduledTransactionRow(transaction, state, onEvent, navigateTo)
            }
        }
    }
}

@Composable
internal fun ScheduledTransactionRow(
    transaction: ScheduledTransaction,
    state: ScheduledState,
    onEvent: (ScheduledEvent) -> Unit,
    navigateTo: (RoutingNames) -> Unit,
) {
    Row(modifier = Modifier.padding(4.dp)) {
        when (transaction.type) {
            TransactionType.EXPENSE, TransactionType.INCOME, TransactionType.REFUND -> {
                TransactionWithCategoryCard(transaction, state, onEvent)
            }

            TransactionType.TRANSFER -> {
                TransferCard(transaction, state, onEvent)
            }

            else -> {}
        }

        if (state.showingContextMenu && state.selectedTransaction == transaction) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TransactionContextMenu(state, onEvent, navigateTo)
            }
        }
    }
}

@Composable
private fun RepeatInterval(transaction: ScheduledTransaction) {
    if (transaction.isLastOccurrence) return

    Text(
        text = stringResource(
            AppText.repeat_interval,
            transaction.interval,
            transaction.intervalType.unitLabel(transaction.interval),
        ),
        style = Typography.bodySmall,
    )
}

@Composable
fun TransactionWithCategoryCard(
    transaction: ScheduledTransaction,
    state: ScheduledState,
    onEvent: (ScheduledEvent) -> Unit,
) {
    // IntrinsicSize won't work because of bug https://issuetracker.google.com/issues/365052679?pli=1
    Card(
        colors = CardDefaults.elevatedCardColors(),
        modifier = Modifier
//            .height(IntrinsicSize.Min)
            .combinedClickable(
                onClick = {},
                onLongClick = {
                    onEvent(ScheduledEvent.OpenTransactionContextMenu(transaction))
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
                Text(
                    text = category.name,
                    style = Typography.titleMedium,
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 2,
                )
                Text(
                    text = account.name,
                    style = Typography.titleSmall,
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 2,
                )

                val dateText =
                    "${stringResource(AppText.next_date)}: ${formatShortDate(transaction.realNextDate)}"
                Text(text = dateText, style = Typography.bodySmall)

                RepeatInterval(transaction)

                if (transaction.comment.isNotEmpty()) {
                    Text(text = transaction.comment, style = Typography.bodySmall, maxLines = 5)
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .weight(1f),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.Center,
            ) {
                val color =
                    if (transaction.type == TransactionType.EXPENSE) Color.Red else DarkGreen
                val amount = PriceFormatter.formatPrice(
                    transaction.sourceAmount,
                    transaction.sourceCurrency.symbol,
                )
                Text(amount, color = color, maxLines = 2)
            }
        }
    }
}

@Composable
fun TransferCard(transaction: ScheduledTransaction, state: ScheduledState, onEvent: (ScheduledEvent) -> Unit) {
    Card(
        colors = CardDefaults.elevatedCardColors(),
        modifier =
        Modifier
            .combinedClickable(
                onClick = {},
                onLongClick = {
                    onEvent(ScheduledEvent.OpenTransactionContextMenu(transaction))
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

                val dateText = formatShortDate(transaction.realNextDate)
                Text(text = dateText, style = Typography.bodySmall)

                RepeatInterval(transaction)

                if (transaction.comment.isNotEmpty()) {
                    Text(text = transaction.comment, style = Typography.bodySmall, maxLines = 5)
                }
            }
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.Center,
            ) {
                val priceText = PriceFormatter.formatPrice(
                    transaction.sourceAmount,
                    transaction.sourceCurrency.symbol,
                )
                Text(priceText)

                if (transaction.sourceCurrency != transaction.targetCurrency) {
                    val priceText =
                        PriceFormatter.formatPrice(
                            transaction.targetAmount ?: BigDecimal.ZERO,
                            transaction.targetCurrency.symbol,
                        )
                    Text(priceText)
                }
            }
        }
    }
}

@Composable
fun TransactionContextMenu(
    state: ScheduledState,
    onEvent: (ScheduledEvent) -> Unit,
    navigateTo: (RoutingNames) -> Unit,
) {
    DropdownMenu(
        expanded = state.showingContextMenu,
        onDismissRequest = { onEvent(ScheduledEvent.CloseTransactionContextMenu) },
    ) {
        state.selectedTransaction?.let { selectedTransaction ->
            if (state.isNextOccurrence(selectedTransaction)) {
                DropdownMenuItem(
                    text = {
                        Text(
                            stringResource(AppText.scheduled_confirm),
                            style = Typography.labelLarge,
                        )
                    },
                    onClick = {
                        onEvent(ScheduledEvent.AddTransaction(selectedTransaction))
                    },
                )
                DropdownMenuItem(
                    text = {
                        Text(
                            stringResource(AppText.scheduled_skip),
                            style = Typography.labelLarge,
                        )
                    },
                    onClick = {
                        onEvent(ScheduledEvent.SkipTransaction(selectedTransaction))
                    },
                )
            }
            DropdownMenuItem(
                text = {
                    Text(
                        stringResource(AppText.scheduled_edit),
                        style = Typography.labelLarge,
                    )
                },
                onClick = {
                    // TODO: Edit scheduled transaction
                    navigateTo(RoutingNames.EditScheduledTransaction(selectedTransaction.id))
                    onEvent(ScheduledEvent.CloseTransactionContextMenu)
                },
            )
            DropdownMenuItem(
                text = {
                    Text(
                        stringResource(AppText.scheduled_remove),
                        style = Typography.labelLarge,
                        color = Color.Red,
                    )
                },
                onClick = {
                    onEvent(ScheduledEvent.RemoveTransaction(selectedTransaction))
                },
            )
        }
    }
}

@Preview(showBackground = false)
@Preview(locale = "es", showBackground = true)
@ExperimentalMaterial3Api
@Composable
fun TransactionsScreenPreview() {
    WhereIsMyMoneyTheme(darkTheme = false) {
        ScheduledScreenContent(
            state = ScheduledState(
                listOf(
                    ScheduledTransaction(
                        categoryId = 1,
                        accountId = 1,
                        count = 1,
                        sourceAmount = BigDecimal("200"),
                        sourceCurrency = DEFAULT_CURRENCY,
                    ),
                    ScheduledTransaction(
                        categoryId = 2,
                        accountId = 1,
                        sourceAmount = BigDecimal("250000000"),
                        sourceCurrency = DEFAULT_CURRENCY,
                        type = TransactionType.INCOME,
                        realNextDate = LocalDate.of(2026, 8, 12),
                    ),
                    ScheduledTransaction(
                        accountId = 1,
                        targetAccountId = 2,
                        sourceAmount = BigDecimal("250"),
                        sourceCurrency = DEFAULT_CURRENCY,
                        targetAmount = BigDecimal("250"),
                        targetCurrency = DEFAULT_CURRENCY,
                        type = TransactionType.TRANSFER,
                        count = 1,
                        realNextDate = LocalDate.of(2026, 8, 12),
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
