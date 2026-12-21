package ru.glockapps.whereismymoney.screens.scheduled

import android.icu.text.CompactDecimalFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.glockapps.whereismymoney.common.composable.PeriodSelector
import ru.glockapps.whereismymoney.common.composable.dateLocale
import ru.glockapps.whereismymoney.common.composable.formatShortDate
import ru.glockapps.whereismymoney.common.composable.formatToMonthAndYear
import ru.glockapps.whereismymoney.common.ext.isNegative
import ru.glockapps.whereismymoney.common.ext.round
import ru.glockapps.whereismymoney.common.models.currency.PriceFormatter
import ru.glockapps.whereismymoney.common.theme.DarkGreen
import ru.glockapps.whereismymoney.common.theme.Typography
import ru.glockapps.whereismymoney.common.theme.WhereIsMyMoneyTheme
import ru.glockapps.whereismymoney.main.RoutingNames
import ru.glockapps.whereismymoney.model.database.entities.Account
import ru.glockapps.whereismymoney.model.database.entities.Category
import ru.glockapps.whereismymoney.model.database.entities.ScheduledTransaction
import java.math.BigDecimal
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale
import ru.glockapps.whereismymoney.R.string as AppText

@Composable
fun ScheduledCalendar(
    state: ScheduledState,
    onEvent: (ScheduledEvent) -> Unit,
    navigateTo: (RoutingNames) -> Unit,
) {
    val transactions = state.selectedDayTransactions
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        item { CalendarOverview(state, onEvent) }
        item {
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            Text(
                text = formatShortDate(state.selectedDate),
                style = Typography.titleMedium,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            )
        }
        if (transactions.isEmpty()) {
            item {
                Text(
                    text = stringResource(AppText.scheduled_day_empty),
                    style = Typography.bodyMedium,
                    color = colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        }
        items(transactions, key = { "${it.id}:${it.plannedNextDate}" }) { transaction ->
            ScheduledTransactionRow(transaction, state, onEvent, navigateTo)
        }
    }
}

@Composable
private fun CalendarOverview(state: ScheduledState, onEvent: (ScheduledEvent) -> Unit) {
    val calendar = state.calendar
    val currencySymbol = state.settings.defaultCurrency.symbol
    Column {
        PeriodSelector(
            title = formatToMonthAndYear(state.calendarMonth.atDay(1)),
            onPrevious = { onEvent(ScheduledEvent.PreviousMonth) },
            onNext = { onEvent(ScheduledEvent.NextMonth) },
            previousEnabled = state.canShowPreviousMonth,
        )

        CalendarGrid(state.calendarMonth, calendar.dayTotals, state.today, state.selectedDate) {
            onEvent(ScheduledEvent.SelectDate(it))
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

        SummaryRow(
            title = stringResource(AppText.incomes),
            amount = PriceFormatter.formatPrice(calendar.income, currencySymbol),
            color = DarkGreen,
        )
        SummaryRow(
            title = stringResource(AppText.expenses),
            amount = PriceFormatter.formatPrice(calendar.expense, currencySymbol),
            color = Color.Red,
        )
        SummaryRow(
            title = stringResource(AppText.scheduled_forecast_balance),
            amount = PriceFormatter.formatPrice(calendar.forecastBalance, currencySymbol),
            color = if (calendar.forecastBalance.isNegative()) Color.Red else DarkGreen,
        )
    }
}

/** Month grid, weeks start on Monday */
@Composable
private fun CalendarGrid(
    month: YearMonth,
    dayTotals: Map<LocalDate, BigDecimal>,
    today: LocalDate,
    selectedDate: LocalDate,
    onSelect: (LocalDate) -> Unit,
) {
    val locale = dateLocale()
    val offset = month.atDay(1).dayOfWeek.value - 1
    val weeks = (offset + month.lengthOfMonth() + DAYS_IN_WEEK - 1) / DAYS_IN_WEEK

    Column(modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp)) {
        Row {
            DayOfWeek.entries.forEach { dayOfWeek ->
                Text(
                    text = dayOfWeek.getDisplayName(TextStyle.SHORT_STANDALONE, locale),
                    style = Typography.labelMedium,
                    color = colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        repeat(weeks) { week ->
            Row {
                repeat(DAYS_IN_WEEK) { weekDay ->
                    val day = week * DAYS_IN_WEEK + weekDay - offset + 1
                    if (day in 1..month.lengthOfMonth()) {
                        val date = month.atDay(day)
                        DayCell(
                            date = date,
                            total = dayTotals[date],
                            isToday = date == today,
                            isPast = date < today,
                            selected = date == selectedDate,
                            locale = locale,
                            onClick = { onSelect(date) },
                        )
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun RowScope.DayCell(
    date: LocalDate,
    total: BigDecimal?,
    isToday: Boolean,
    isPast: Boolean,
    selected: Boolean,
    locale: Locale,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(6.dp)
    Column(
        modifier = Modifier
            .weight(1f)
            .heightIn(min = 56.dp)
            .padding(2.dp)
            .clip(shape)
            .then(if (selected) Modifier.border(1.dp, colorScheme.primary, shape) else Modifier)
            .selectable(selected = selected, onClick = onClick)
            .background(if (isToday) colorScheme.primaryContainer else colorScheme.surfaceContainer)
            .padding(2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = date.dayOfMonth.toString(),
            style = Typography.bodyMedium,
            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
            color = if (isPast) colorScheme.onSurfaceVariant else colorScheme.onSurface,
        )

        if (total != null) {
            // Shrinks instead of cutting digits off, so the shown number is never wrong
            BasicText(
                text = formatDayTotal(total, locale),
                style = Typography.labelSmall.copy(color = if (total.isNegative()) Color.Red else DarkGreen),
                maxLines = 1,
                autoSize = TextAutoSize.StepBased(
                    minFontSize = MIN_DAY_TOTAL_FONT_SIZE,
                    maxFontSize = Typography.labelSmall.fontSize,
                ),
            )
        }
    }
}

@Composable
private fun SummaryRow(title: String, amount: String, color: Color) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = title, style = Typography.titleMedium)
        Text(text = amount, style = Typography.titleMedium, color = color)
    }
}

/** Whole units without the sign (the color shows it), from a million in the short form: 1.2M */
private fun formatDayTotal(total: BigDecimal, locale: Locale): String {
    val amount = total.abs()
    return when (amount >= COMPACT_FORMAT_FROM) {
        true -> CompactDecimalFormat.getInstance(locale, CompactDecimalFormat.CompactStyle.SHORT)
            .apply { maximumFractionDigits = 1 }
            .format(amount)

        false -> String.format(locale, "%,.0f", amount.round(0))
    }
}

private const val DAYS_IN_WEEK = 7
private val COMPACT_FORMAT_FROM = BigDecimal("1000000")
private val MIN_DAY_TOTAL_FONT_SIZE = 6.sp

@Preview(showBackground = true)
@Preview(locale = "es", showBackground = true)
@Composable
fun ScheduledCalendarPreview() {
    val month = YearMonth.now()
    WhereIsMyMoneyTheme(darkTheme = true) {
        Surface {
            ScheduledCalendar(
                state = ScheduledState(
                    calendarMonth = month,
                    selectedDate = month.atDay(15),
                    accounts = listOf(Account(id = 1, name = "Cash")),
                    categories = listOf(Category(id = 1, name = "Groceries")),
                    calendar = ScheduledMonth(
                        month = month,
                        dayTotals = mapOf(
                            month.atDay(1) to -BigDecimal("1250"),
                            month.atDay(5) to BigDecimal("3400"),
                            month.atDay(15) to -BigDecimal("48.5"),
                            month.atEndOfMonth() to BigDecimal("125000"),
                        ),
                        transactionsByDate = mapOf(
                            month.atDay(15) to listOf(
                                ScheduledTransaction(
                                    id = 1,
                                    accountId = 1,
                                    categoryId = 1,
                                    plannedNextDate = month.atDay(15),
                                    count = 1,
                                    sourceAmount = BigDecimal("48.5"),
                                ),
                            ),
                        ),
                        income = BigDecimal("128400"),
                        expense = BigDecimal("1298.5"),
                        forecastBalance = BigDecimal("131250.75"),
                    ),
                ),
                onEvent = {},
                navigateTo = {},
            )
        }
    }
}
