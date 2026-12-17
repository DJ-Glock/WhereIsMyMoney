package ru.glockapps.whereismymoney.screens.transactions.addedit

import android.annotation.SuppressLint
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TimePicker
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.fromColorLong
import androidx.compose.ui.graphics.toColorLong
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.withResumed
import androidx.navigation.NavController
import ru.glockapps.whereismymoney.common.composable.BasicToolbar
import ru.glockapps.whereismymoney.common.composable.DropdownSelectorNoLabel
import ru.glockapps.whereismymoney.common.composable.TimePickerDialog
import ru.glockapps.whereismymoney.common.ext.withoutForbiddenChars
import ru.glockapps.whereismymoney.common.models.currency.PriceFormatter
import ru.glockapps.whereismymoney.common.models.currency.PriceFormatter.DECIMAL_SEPARATOR
import ru.glockapps.whereismymoney.common.models.currency.PriceFormatter.DEFAULT_CURRENCY
import ru.glockapps.whereismymoney.common.models.date.DateConverter.IS_24_HOURS_LOCALE
import ru.glockapps.whereismymoney.common.models.date.DateConverter.formatShortDate
import ru.glockapps.whereismymoney.common.models.date.DateConverter.formatShortTime
import ru.glockapps.whereismymoney.common.models.impl.GenericDropdownListItem
import ru.glockapps.whereismymoney.common.theme.Typography
import ru.glockapps.whereismymoney.common.theme.WhereIsMyMoneyTheme
import ru.glockapps.whereismymoney.main.getResourceId
import ru.glockapps.whereismymoney.main.getStringResourceId
import ru.glockapps.whereismymoney.main.navigateUpOnce
import ru.glockapps.whereismymoney.model.database.entities.Account
import ru.glockapps.whereismymoney.model.database.entities.Category
import ru.glockapps.whereismymoney.model.defaults.AccountIcons.DEFAULT_ACCOUNT_ICON_NAME
import ru.glockapps.whereismymoney.model.defaults.Constants.BACKSPACE_SYMBOL
import ru.glockapps.whereismymoney.model.defaults.Constants.CLOSE_SYMBOL
import ru.glockapps.whereismymoney.model.defaults.Constants.DIVIDE_SYMBOL
import ru.glockapps.whereismymoney.model.defaults.Constants.ENTER_SYMBOL
import ru.glockapps.whereismymoney.model.defaults.Constants.EQUALS_SYMBOL
import ru.glockapps.whereismymoney.model.defaults.Constants.MINUS_SYMBOL
import ru.glockapps.whereismymoney.model.defaults.Constants.MULTIPLY_SYMBOL
import ru.glockapps.whereismymoney.model.defaults.Constants.PLUS_SYMBOL
import ru.glockapps.whereismymoney.model.defaults.ExpenseIcons.DEFAULT_EXPENSE_ICON_NAME
import ru.glockapps.whereismymoney.model.defaults.IncomeIcons.DEFAULT_INCOME_ICON_NAME
import ru.glockapps.whereismymoney.model.enums.account.AccountType
import ru.glockapps.whereismymoney.model.enums.category.CategoryType
import ru.glockapps.whereismymoney.model.enums.transaction.HolidayStrategy
import ru.glockapps.whereismymoney.model.enums.transaction.IntervalType
import ru.glockapps.whereismymoney.model.enums.transaction.TransactionType
import ru.glockapps.whereismymoney.screens.categories.CategoriesPopup
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Currency
import ru.glockapps.whereismymoney.R.drawable as AppIcon
import ru.glockapps.whereismymoney.R.string as AppText

@Composable
@ExperimentalMaterial3Api
fun AddTransactionScreen(
    navController: NavController,
    transactionType: TransactionType? = null,
    accountId: Int? = null,
    categoryId: Int? = null,
    editedTransactionId: Int? = null,
    editedScheduledTransactionId: Int? = null,
    refundedTransactionId: Int? = null,
    viewModel: AddEditTransactionViewModel = hiltViewModel(),
) {
    val state: AddEditTransactionState by viewModel.state.collectAsState()
    var viewLoaded by remember { mutableStateOf(false) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    LaunchedEffect(Unit) {
        if (!viewLoaded) {
            // Pickers are opened with withResumed: the screen is resumed once its opening transition is finished
            if (refundedTransactionId != null) {
                viewModel.onEvent(AddEditTransactionEvent.SetRefundedTransactionId(refundedTransactionId))
            } else if (editedTransactionId == null && editedScheduledTransactionId == null) {
                transactionType?.let { viewModel.onEvent(AddEditTransactionEvent.SetEditTransactionType(it)) }

                categoryId?.let {
                    viewModel.onEvent(AddEditTransactionEvent.SetParentCategoryId(it))
                    lifecycle.withResumed {
                        viewModel.onEvent(AddEditTransactionEvent.OpenSourceAccountPopup)
                    }
                }

                accountId?.let {
                    viewModel.onEvent(AddEditTransactionEvent.SetSourceAccountId(it))

                    lifecycle.withResumed {
                        when (transactionType) {
                            TransactionType.EXPENSE, TransactionType.REFUND, TransactionType.INCOME -> {
                                viewModel.onEvent(AddEditTransactionEvent.OpenCategoriesPopup)
                            }

                            TransactionType.TRANSFER -> {
                                viewModel.onEvent(AddEditTransactionEvent.OpenTargetAccountPopup)
                            }

                            else -> {}
                        }
                    }
                }
            } else if (editedTransactionId != null) {
                viewModel.onEvent(AddEditTransactionEvent.SetEditedTransactionId(editedTransactionId))
            } else if (editedScheduledTransactionId != null) {
                viewModel.onEvent(AddEditTransactionEvent.SetEditedScheduledTransactionId(editedScheduledTransactionId))
            }

            viewLoaded = true
        }
    }

    val navigateUp = { navController.navigateUpOnce() }

    AddTransactionScreenContent(state, viewModel::onEvent, navigateUp)
}

@SuppressLint("UnusedMaterial3ScaffoldPaddingParameter", "DiscouragedApi")
@Composable
@ExperimentalMaterial3Api
fun AddTransactionScreenContent(
    state: AddEditTransactionState,
    onEvent: (AddEditTransactionEvent) -> Unit,
    navigateUp: () -> Boolean,
) {
    val focusManager = LocalFocusManager.current

    Scaffold {
        Column(modifier = Modifier.fillMaxSize()) {
            val title = when (state.editingTransaction) {
                true -> {
                    when (state.transactionType) {
                        TransactionType.INCOME -> AppText.edit_income_transaction
                        TransactionType.EXPENSE -> AppText.edit_expense_transaction
                        TransactionType.TRANSFER -> AppText.edit_transfer_transaction
                        TransactionType.REFUND -> AppText.edit_refund_transaction
                        TransactionType.CORRECTION -> AppText.edit_correction_transaction
                    }
                }

                false -> {
                    when (state.transactionType) {
                        TransactionType.INCOME -> AppText.new_income_transaction
                        TransactionType.EXPENSE -> AppText.new_expense_transaction
                        TransactionType.TRANSFER -> AppText.new_transfer_transaction
                        TransactionType.REFUND -> AppText.new_refund_transaction
                        TransactionType.CORRECTION -> AppText.new_correction_transaction
                    }
                }
            }

            BasicToolbar(title = title, actions = {
                if (!state.editingTransaction) {
                    Row {
                        if (!listOf(
                                TransactionType.CORRECTION,
                                TransactionType.REFUND,
                            ).contains(state.transactionType)
                        ) {
                            Box(
                                modifier = Modifier
                                    .padding(end = 8.dp)
                                    .clickable(onClick = {
                                        onEvent(AddEditTransactionEvent.SwitchSchedulingTransaction)
                                    }),
                            ) {
                                val tintColor = when (state.scheduledTransaction) {
                                    true -> colorScheme.surfaceContainerLowest
                                    false -> colorScheme.primary
                                }
                                Icon(
                                    painterResource(AppIcon.ic_btn_calendar),
                                    modifier = Modifier.size(32.dp),
                                    tint = tintColor,
                                    contentDescription = "",
                                )
                            }
                        }

                        val iconId = when (state.transactionType) {
                            TransactionType.INCOME -> AppIcon.ic_btn_income
                            TransactionType.EXPENSE -> AppIcon.ic_btn_expense
                            TransactionType.TRANSFER -> AppIcon.ic_btn_transfer
                            TransactionType.REFUND -> AppIcon.ic_btn_income
                            TransactionType.CORRECTION -> AppIcon.ic_btn_correction
                        }

                        Box(
                            modifier = Modifier
                                .padding(end = 8.dp)
                                .combinedClickable(
                                    onClick = { onEvent(AddEditTransactionEvent.SwitchEditTransactionType) },
                                    onLongClick = { onEvent(AddEditTransactionEvent.OpenContextMenu) },
                                ),
                        ) {
                            Icon(painterResource(iconId), modifier = Modifier.size(32.dp), contentDescription = "")
                        }

                        if (state.showingContextMenu) {
                            AddTransactionContextMenu(state, onEvent)
                        }
                    }
                }
            })

            // Form: fills the space above the keypad and scrolls when it doesn't fit
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .background(colorScheme.background),
                verticalArrangement = Arrangement.Bottom,
            ) {
                HorizontalDivider(color = colorScheme.primary)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                ) {
                    Column(modifier = Modifier.fillMaxWidth(0.5f)) {
                        AccountBox(
                            account = state.sourceAccount,
                            focusManager = focusManager,
                            onEvent = { onEvent(AddEditTransactionEvent.OpenSourceAccountPopup) },
                        )
                    }

                    VerticalDivider(color = colorScheme.primary)

                    Column(modifier = Modifier.fillMaxWidth()) {
                        when (state.transactionType) {
                            TransactionType.EXPENSE, TransactionType.INCOME, TransactionType.REFUND -> {
                                CategoryBox(
                                    transactionType = state.transactionType,
                                    category = state.parentCategory,
                                    focusManager = focusManager,
                                    onEvent = onEvent,
                                )
                            }

                            TransactionType.TRANSFER -> {
                                AccountBox(
                                    account = state.targetAccount,
                                    focusManager = focusManager,
                                    onEvent = { onEvent(AddEditTransactionEvent.OpenTargetAccountPopup) },
                                )
                            }

                            TransactionType.CORRECTION -> {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(colorScheme.background),
                                ) { }
                            }
                        }
                    }
                }

                if ((
                        state.transactionType == TransactionType.EXPENSE ||
                            state.transactionType == TransactionType.INCOME ||
                            state.transactionType == TransactionType.REFUND
                        ) &&
                    state.childCategories.isNotEmpty()
                ) {
                    ChildCategoriesBox(
                        selectedChildCategory = state.childCategory,
                        childCategories = state.childCategories,
                        onEvent = onEvent,
                        focusManager,
                    )
                }

                if (state.transactionType == TransactionType.TRANSFER && !state.editingTransaction) {
                    HorizontalDivider(color = colorScheme.primary)
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                    ) {
                        Column(modifier = Modifier.fillMaxWidth(0.5f)) {
                            BalanceBox(state.sourceAccount, focusManager)
                        }
                        VerticalDivider(color = colorScheme.primary)
                        Column {
                            BalanceBox(state.targetAccount, focusManager)
                        }
                    }
                }
                HorizontalDivider(color = colorScheme.primary)

                val source = state.sourceAccount
                val target = state.targetAccount
                val sourceActive = state.activeField == TransactionField.AMOUNT
                CalculatorField(
                    text = amountText(
                        state,
                        state.amount,
                        source?.currency?.symbol ?: DEFAULT_CURRENCY.symbol,
                        sourceActive,
                    ),
                    active = sourceActive,
                    focusManager = focusManager,
                ) { onEvent(AddEditTransactionEvent.SelectAmount) }

                if (state.transactionType == TransactionType.TRANSFER && source != null && target != null &&
                    source.currency != target.currency
                ) {
                    val rateActive = state.activeField == TransactionField.RATE
                    val rate = calculationText(state, state.rate, rateActive)
                    CalculatorField(
                        text = stringResource(
                            AppText.transfer_rate,
                            source.currency.currencyCode,
                            rate,
                            target.currency.currencyCode,
                        ),
                        style = Typography.titleMedium,
                        active = rateActive,
                        focusManager = focusManager,
                    ) { onEvent(AddEditTransactionEvent.SelectRate) }

                    val targetActive = state.activeField == TransactionField.TARGET_AMOUNT
                    CalculatorField(
                        text = amountText(state, state.targetAmount, target.currency.symbol, targetActive),
                        active = targetActive,
                        focusManager = focusManager,
                    ) { onEvent(AddEditTransactionEvent.SelectTargetAmount) }
                }

                Row(
                    modifier = Modifier
                        .heightIn(min = TextFieldDefaults.MinHeight)
                        .fillMaxWidth()
                        .background(colorScheme.inversePrimary),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextField(
                        modifier = Modifier.fillMaxWidth(),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = colorScheme.background,
                            unfocusedContainerColor = colorScheme.background,
                            focusedIndicatorColor = colorScheme.background,
                            unfocusedIndicatorColor = colorScheme.background,
                        ),
                        placeholder = {
                            Text(
                                text = stringResource(AppText.note),
                                modifier = Modifier.fillMaxWidth(),
                                textAlign = TextAlign.Center,
                                style = Typography.titleSmall.copy(
                                    textAlign = TextAlign.Center,
                                    fontStyle = FontStyle.Italic,
                                ),
                            )
                        },
                        value = state.comment,
                        singleLine = true,
                        textStyle = Typography.titleMedium.copy(
                            textAlign = TextAlign.Center,
                            fontStyle = FontStyle.Italic,
                        ),
                        onValueChange = { value ->
                            onEvent(AddEditTransactionEvent.SetNote(value.withoutForbiddenChars()))
                        },
                        keyboardOptions = KeyboardOptions.Default.copy(
                            capitalization = KeyboardCapitalization.Sentences,
                        ),
                    )
                }

                HorizontalDivider(color = colorScheme.primary)

                if (!state.scheduledTransaction) {
                    Row(
                        modifier = Modifier
                            .height(50.dp)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val dateText = formatShortDate(state.dateTime.toLocalDate())
                        Text(
                            text = dateText,
                            style = Typography.titleMedium,
                            maxLines = 1,
                            modifier = Modifier
                                .padding(end = 8.dp)
                                .clickable(
                                    onClick = {
                                        onEvent(AddEditTransactionEvent.OpenDatePicker)
                                    },
                                ),
                        )

                        val timeText = formatShortTime(state.dateTime)
                        Text(
                            text = timeText,
                            style = Typography.titleMedium,
                            maxLines = 1,
                            modifier = Modifier
                                .padding(end = 8.dp)
                                .clickable(
                                    onClick = {
                                        onEvent(AddEditTransactionEvent.OpenTimePicker)
                                    },
                                ),
                        )
                    }
                }

                if (state.scheduledTransaction) {
                    Row(
                        modifier = Modifier
                            .height(50.dp)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val dateText = formatShortDate(state.plannedDate)
                        val plannedText = "${stringResource(AppText.planned_date)}: $dateText"

                        Text(
                            text = plannedText,
                            style = Typography.titleMedium,
                            maxLines = 1,
                            modifier = Modifier
                                .padding(end = 8.dp)
                                .clickable(
                                    onClick = {
                                        onEvent(AddEditTransactionEvent.OpenDatePicker)
                                    },
                                ),
                        )
                    }

                    HorizontalDivider(color = colorScheme.primary)

                    Row(
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .height(50.dp)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.Start,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val repeatEvery = stringResource(AppText.repeat_every)

                        Text(
                            text = repeatEvery,
                            style = Typography.titleMedium,
                            maxLines = 1,
                            modifier = Modifier.padding(end = 8.dp),
                        )

                        TextField(
                            modifier = Modifier.width(70.dp),
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = colorScheme.background,
                                unfocusedContainerColor = colorScheme.background,
                                unfocusedIndicatorColor = colorScheme.background,
                            ),
                            value = state.intervalCount,
                            singleLine = true,
                            placeholder = {},
                            textStyle = Typography.titleMedium.copy(textAlign = TextAlign.Center),
                            onValueChange = { value ->
                                onEvent(AddEditTransactionEvent.SetIntervalCount(value.withoutForbiddenChars()))
                            },
                            keyboardOptions = KeyboardOptions.Default.copy(keyboardType = KeyboardType.Number),
                        )

                        val intervalOptions = IntervalType.entries.map {
                            GenericDropdownListItem(
                                stringResource(getStringResourceId(it.name)),
                                it,
                            )
                        }
                        DropdownSelectorNoLabel(
                            options = intervalOptions,
                            selection = GenericDropdownListItem(
                                stringResource(getStringResourceId(state.intervalType.name)),
                                state.intervalType,
                            ),
                            modifier = Modifier.fillMaxHeight(),
                            mainTextStyle = Typography.titleMedium,
                            listTextStyle = Typography.titleSmall,
                            onNewValue = { newValue ->
                                onEvent(
                                    AddEditTransactionEvent.SetIntervalType(
                                        newValue.value as? IntervalType ?: IntervalType.MONTH,
                                    ),
                                )
                            },
                            colors = TextFieldDefaults.colors().copy(
                                focusedContainerColor = colorScheme.background,
                                unfocusedContainerColor = colorScheme.background,
                                focusedIndicatorColor = colorScheme.background,
                                unfocusedIndicatorColor = colorScheme.background,
                            ),
                        )
                    }

                    HorizontalDivider(color = colorScheme.primary)
                    Row(
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .height(50.dp)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.Start,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val repeatCount = stringResource(AppText.repeat_count)

                        Text(
                            text = repeatCount,
                            style = Typography.titleMedium,
                            maxLines = 1,
                            modifier = Modifier.padding(end = 8.dp),
                        )

                        TextField(
                            modifier = Modifier.width(70.dp),
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = colorScheme.background,
                                unfocusedContainerColor = colorScheme.background,
                                unfocusedIndicatorColor = colorScheme.background,
                            ),
                            value = state.repeatCount,
                            singleLine = true,
                            placeholder = {},
                            textStyle = Typography.titleMedium.copy(textAlign = TextAlign.Center),
                            onValueChange = { value ->
                                onEvent(AddEditTransactionEvent.SetRepeatCount(value.withoutForbiddenChars()))
                            },
                            keyboardOptions = KeyboardOptions.Default.copy(keyboardType = KeyboardType.Number),
                        )
                    }

                    HorizontalDivider(color = colorScheme.primary)
                    Row(
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .height(50.dp)
                            .fillMaxSize(),
                        horizontalArrangement = Arrangement.Start,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val whenHoliday = stringResource(AppText.when_weekend)

                        Text(
                            text = whenHoliday,
                            style = Typography.titleMedium,
                            maxLines = 1,
                            modifier = Modifier.padding(end = 8.dp),
                        )

                        val strategyOptions = HolidayStrategy.entries.map {
                            GenericDropdownListItem(
                                stringResource(getStringResourceId(it.name)),
                                it,
                            )
                        }
                        DropdownSelectorNoLabel(
                            options = strategyOptions,
                            selection = GenericDropdownListItem(
                                stringResource(getStringResourceId(state.holidayStrategy.name)),
                                state.holidayStrategy,
                            ),
                            modifier = Modifier.fillMaxHeight(),
                            mainTextStyle = Typography.titleMedium,
                            listTextStyle = Typography.titleSmall,
                            onNewValue = { newValue ->
                                onEvent(
                                    AddEditTransactionEvent.SetHolidayStrategy(
                                        newValue.value as? HolidayStrategy ?: HolidayStrategy.SAME_DAY,
                                    ),
                                )
                            },
                            colors = TextFieldDefaults.colors().copy(
                                focusedContainerColor = colorScheme.background,
                                unfocusedContainerColor = colorScheme.background,
                                focusedIndicatorColor = colorScheme.background,
                                unfocusedIndicatorColor = colorScheme.background,
                            ),
                        )
                    }
                }

                if (state.choosingSourceAccount) {
                    AccountsPopup(
                        onDismiss = { onEvent(AddEditTransactionEvent.CloseAccountsPopup) },
                        accounts = state.groupsAndAccounts,
                        accountToSkip = state.targetAccount,
                        settings = state.settings,
                        fxRates = state.fxRates,
                    ) { selectedAccountId ->
                        onEvent(AddEditTransactionEvent.SetSourceAccountId(selectedAccountId))
                        onEvent(AddEditTransactionEvent.CloseAccountsPopup)
                    }
                }

                if (state.choosingTargetAccount) {
                    AccountsPopup(
                        onDismiss = { onEvent(AddEditTransactionEvent.CloseAccountsPopup) },
                        accounts = state.groupsAndAccounts,
                        accountToSkip = state.sourceAccount,
                        settings = state.settings,
                        fxRates = state.fxRates,
                    ) { selectedAccountId ->
                        onEvent(AddEditTransactionEvent.SetTargetAccountId(selectedAccountId))
                        onEvent(AddEditTransactionEvent.CloseAccountsPopup)
                    }
                }

                if (state.showingDatePicker) {
                    val currentDate = when (state.scheduledTransaction) {
                        true -> state.plannedDate
                        else -> state.dateTime.toLocalDate()
                    }

                    val datePickerState = rememberDatePickerState(
                        initialSelectedDateMillis = currentDate
                            .atStartOfDay(ZoneId.of(ZoneOffset.UTC.id))
                            .toInstant()
                            .toEpochMilli(),
                    )

                    DatePickerDialog(
                        onDismissRequest = { onEvent(AddEditTransactionEvent.CloseDatePicker) },
                        confirmButton = {
                            TextButton(onClick = {
                                val date = datePickerState.selectedDateMillis
                                    ?.let { Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }
                                    ?: currentDate
                                val time = state.dateTime.toLocalTime()
                                val dateTime = LocalDateTime.of(date, time)

                                onEvent(AddEditTransactionEvent.SetDateTime(dateTime))
                                onEvent(AddEditTransactionEvent.CloseDatePicker)
                            }) {
                                Text(stringResource(AppText.ok))
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { onEvent(AddEditTransactionEvent.CloseDatePicker) }) {
                                Text(stringResource(AppText.cancel))
                            }
                        },
                    ) {
                        DatePicker(state = datePickerState)
                    }
                }

                if (state.showingTimePicker) {
                    val currentTime = state.dateTime
                    val timePickerState = rememberTimePickerState(
                        initialHour = currentTime.hour,
                        initialMinute = currentTime.minute,
                        is24Hour = IS_24_HOURS_LOCALE,
                    )

                    TimePickerDialog(
                        onDismiss = { onEvent(AddEditTransactionEvent.CloseTimePicker) },
                        onConfirm = {
                            val time = LocalTime.of(timePickerState.hour, timePickerState.minute)
                            val date = state.dateTime.toLocalDate()
                            val dateTime = LocalDateTime.of(date, time)
                            onEvent(AddEditTransactionEvent.SetDateTime(dateTime))
                            onEvent(AddEditTransactionEvent.CloseTimePicker)
                        },
                    ) {
                        TimePicker(
                            state = timePickerState,
                        )
                    }
                }
            }

            // Keypad: stays at the bottom, not scrolled with the form
            HorizontalDivider(color = colorScheme.primary)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colorScheme.background)
                    .padding(top = 2.dp),
            ) {
                val lines = when (state.transactionType) {
                    TransactionType.CORRECTION -> listOf(
                        listOf("7", "8", "9", BACKSPACE_SYMBOL),
                        listOf("4", "5", "6", ""),
                        listOf("1", "2", "3", CLOSE_SYMBOL),
                        listOf(MINUS_SYMBOL, "0", DECIMAL_SEPARATOR, ENTER_SYMBOL),
                    )

                    else -> listOf(
                        listOf(DIVIDE_SYMBOL, MULTIPLY_SYMBOL, MINUS_SYMBOL, PLUS_SYMBOL),
                        listOf("7", "8", "9", EQUALS_SYMBOL),
                        listOf("4", "5", "6", BACKSPACE_SYMBOL),
                        listOf("1", "2", "3", CLOSE_SYMBOL),
                        listOf("", "0", DECIMAL_SEPARATOR, ENTER_SYMBOL),
                    )
                }

                lines.forEach { line ->
                    CalculatorRow(
                        values = line,
                        onEvent = onEvent,
                        focusManager = focusManager,
                        navigateUp = navigateUp,
                        transactionType = state.transactionType,
                    )
                }
            }

            // Declared here, not in the form: a popup is aligned to its parent,
            // so the grid is shown at the bottom of the screen, over the keypad
            if (state.showingCategoriesPopup) {
                CategoriesPopup(
                    onDismiss = { onEvent(AddEditTransactionEvent.CloseCategoriesPopup) },
                    categories = state.categoriesToChoose,
                    categoryType = state.categoryType,
                ) {
                    onEvent(AddEditTransactionEvent.SetParentCategoryId(it))
                    onEvent(AddEditTransactionEvent.CloseCategoriesPopup)
                }
            }
        }
    }

    if (state.showingSubcategoryRequiredDialog) {
        val dismiss = { onEvent(AddEditTransactionEvent.DismissSubcategoryRequiredDialog) }
        AlertDialog(
            onDismissRequest = dismiss,
            title = { Text(stringResource(AppText.select_subcategory)) },
            text = { Text(stringResource(AppText.subcategory_required_message)) },
            confirmButton = {
                TextButton(onClick = dismiss) {
                    Text(stringResource(AppText.ok))
                }
            },
        )
    }
}

@Composable
private fun CalculatorField(
    text: String,
    active: Boolean,
    focusManager: FocusManager,
    style: TextStyle = Typography.titleLarge,
    onSelect: () -> Unit,
) {
    Row(
        modifier = Modifier
            .height(50.dp)
            .fillMaxWidth()
            .background(if (active) colorScheme.surfaceContainer else colorScheme.background)
            .clickable {
                onSelect()
                focusManager.clearFocus()
            },
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            style = style,
            maxLines = 1,
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        )
    }
    HorizontalDivider(color = colorScheme.primary)
}

private fun amountText(state: AddEditTransactionState, amount: String, symbol: String, active: Boolean): String {
    val priceAndCurrency = PriceFormatter.addSymbol(PriceFormatter.addThousandSeparators(amount), symbol)
    return calculationText(state, priceAndCurrency, active)
}

private fun calculationText(state: AddEditTransactionState, value: String, active: Boolean): String {
    if (!active || state.calcOperand.isEmpty()) return value

    val formattedOperand = PriceFormatter.addThousandSeparators(state.calcOperand)
    return "$formattedOperand ${state.calcOperation} $value"
}

@Composable
fun CalculatorRow(
    values: List<String>,
    onEvent: (AddEditTransactionEvent) -> Unit,
    focusManager: FocusManager,
    navigateUp: () -> Boolean,
    transactionType: TransactionType,
) {
    Row {
        values.forEach { value ->
            fun handleClick(value: String, backspaceEvent: AddEditTransactionEvent) = when (value) {
                BACKSPACE_SYMBOL -> onEvent(backspaceEvent)

                CLOSE_SYMBOL -> navigateUp()

                ENTER_SYMBOL -> onEvent(AddEditTransactionEvent.SaveTransaction(navigateUp))

                DECIMAL_SEPARATOR -> onEvent(AddEditTransactionEvent.PressDecimalSeparatorButton)

                DIVIDE_SYMBOL -> {
                    onEvent(AddEditTransactionEvent.PressDivideButton)
                }

                MULTIPLY_SYMBOL -> {
                    onEvent(AddEditTransactionEvent.PressMultiplyButton)
                }

                MINUS_SYMBOL -> {
                    when (transactionType) {
                        TransactionType.CORRECTION -> onEvent(AddEditTransactionEvent.PressNegativeButton)

                        else -> {
                            onEvent(AddEditTransactionEvent.PressMinusButton)
                        }
                    }
                }

                PLUS_SYMBOL -> {
                    onEvent(AddEditTransactionEvent.PressPlusButton)
                }

                EQUALS_SYMBOL -> {
                    onEvent(AddEditTransactionEvent.PressEqualsButton)
                }

                else -> onEvent(AddEditTransactionEvent.PressNumericButton(value))
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(70.dp)
                    .background(colorScheme.background)
                    .combinedClickable(
                        onClick = {
                            focusManager.clearFocus()
                            handleClick(value, AddEditTransactionEvent.PressBackspaceButton)
                        },
                        onLongClick = {
                            focusManager.clearFocus()
                            handleClick(value, AddEditTransactionEvent.ResetCalculator)
                        },
                    ),
            ) {
                Row(modifier = Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = value,
                        style = Typography.headlineLarge,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
fun AccountBox(account: Account? = null, focusManager: FocusManager, onEvent: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(colorScheme.background)
            .clickable(
                onClick = {
                    focusManager.clearFocus()
                    onEvent()
                },
            ),
    ) {
        Row(modifier = Modifier.padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            if (account != null) {
                val iconName = account.iconName.ifEmpty { DEFAULT_ACCOUNT_ICON_NAME }
                val tintColor = when (account.colorLong.compareTo(0) == 0) {
                    true -> LocalContentColor.current
                    false -> account.color
                }

                Box(
                    modifier = Modifier
                        .size(40.dp)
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
                Text(
                    text = account.name,
                    style = Typography.titleLarge,
                    maxLines = 1,
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(LocalContentColor.current),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(getResourceId(DEFAULT_ACCOUNT_ICON_NAME)),
                        contentDescription = "",
                        modifier = Modifier
                            .size(36.dp)
                            .padding(end = 4.dp),
                    )
                }
                Text(
                    text = stringResource(AppText.select_account),
                    style = Typography.titleMedium,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
fun CategoryBox(
    transactionType: TransactionType,
    category: Category? = null,
    focusManager: FocusManager,
    onEvent: (AddEditTransactionEvent) -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(colorScheme.background)
            .clickable(
                onClick = {
                    focusManager.clearFocus()
                    onEvent(AddEditTransactionEvent.OpenCategoriesPopup)
                },
            ),
    ) {
        Row(modifier = Modifier.padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            if (category != null) {
                val iconName = category.iconName.ifEmpty { DEFAULT_ACCOUNT_ICON_NAME }
                val tintColor = when (category.colorLong.compareTo(0) == 0) {
                    true -> LocalContentColor.current
                    false -> category.color
                }

                Box(
                    modifier = Modifier
                        .size(40.dp)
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

                Text(
                    text = category.name,
                    style = Typography.titleLarge,
                    maxLines = 1,
                )
            } else {
                val iconName = when (transactionType) {
                    TransactionType.INCOME -> DEFAULT_INCOME_ICON_NAME
                    else -> DEFAULT_EXPENSE_ICON_NAME
                }

                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(LocalContentColor.current)
                        .padding(end = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(getResourceId(iconName)),
                        contentDescription = "",
                        modifier = Modifier.size(36.dp),
                    )
                }

                Text(
                    text = stringResource(AppText.select_category),
                    style = Typography.titleMedium,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
fun BalanceBox(account: Account? = null, focusManager: FocusManager) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colorScheme.background)
            .clickable(
                onClick = {
                    focusManager.clearFocus()
                },
            ),
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (account != null) {
                val symbol = account.currency.symbol
                val amount = PriceFormatter.formatPrice(account.balance, symbol)
                Text(
                    text = amount,
                    style = Typography.titleLarge.copy(textAlign = TextAlign.Center),
                    maxLines = 1,
                )
            } else {
                Text(
                    text = "",
                    style = Typography.titleLarge.copy(textAlign = TextAlign.Center),
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
fun ChildCategoriesBox(
    selectedChildCategory: Category?,
    childCategories: List<Category>,
    onEvent: (AddEditTransactionEvent) -> Unit,
    focusManager: FocusManager,
) {
    HorizontalDivider(color = colorScheme.primary)
    Row(
        Modifier
            .background(colorScheme.background)
            .fillMaxWidth()
            .height(50.dp)
            .padding(4.dp),
    ) {
        LazyHorizontalGrid(GridCells.Adaptive(120.dp)) {
            items(childCategories) { childCategory ->
                val cardColors = when (selectedChildCategory == childCategory) {
                    true -> CardDefaults.cardColors(containerColor = colorScheme.primary)
                    else -> CardDefaults.cardColors(containerColor = colorScheme.primaryContainer)
                }

                Card(
                    modifier = Modifier.padding(horizontal = 2.dp),
                    colors = cardColors,
                ) {
                    Row(
                        modifier = Modifier
                            .padding(2.dp)
                            .fillMaxHeight()
                            .clickable {
                                focusManager.clearFocus()
                                onEvent(AddEditTransactionEvent.SetChildCategory(childCategory))
                            },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val tintColor = when (childCategory.colorLong.compareTo(0) == 0) {
                            true -> LocalContentColor.current
                            false -> Color.fromColorLong(childCategory.colorLong)
                        }
                        val iconName = childCategory.iconName.ifEmpty {
                            when (childCategory.type) {
                                CategoryType.EXPENSE -> DEFAULT_EXPENSE_ICON_NAME
                                CategoryType.INCOME -> DEFAULT_INCOME_ICON_NAME
                            }
                        }

                        Box(
                            modifier = Modifier
                                .size(40.dp)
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

                        Text(
                            childCategory.name,
                            style = Typography.titleMedium,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AddTransactionContextMenu(state: AddEditTransactionState, onEvent: (AddEditTransactionEvent) -> Unit) {
    DropdownMenu(
        expanded = state.showingContextMenu,
        onDismissRequest = { onEvent(AddEditTransactionEvent.CloseContextMenu) },
    ) {
        DropdownMenuItem(
            text = {
                Text(
                    stringResource(AppText.new_income_transaction),
                    style = Typography.labelLarge,
                )
            },
            onClick = {
                onEvent(AddEditTransactionEvent.SetEditTransactionType(TransactionType.INCOME))
                onEvent(AddEditTransactionEvent.CloseContextMenu)
                onEvent(AddEditTransactionEvent.ResetCalculator)
            },
        )
        DropdownMenuItem(
            text = {
                Text(
                    stringResource(AppText.new_expense_transaction),
                    style = Typography.labelLarge,
                )
            },
            onClick = {
                onEvent(AddEditTransactionEvent.SetEditTransactionType(TransactionType.EXPENSE))
                onEvent(AddEditTransactionEvent.CloseContextMenu)
                onEvent(AddEditTransactionEvent.ResetCalculator)
            },
        )
        DropdownMenuItem(
            text = {
                Text(
                    stringResource(AppText.new_transfer_transaction),
                    style = Typography.labelLarge,
                )
            },
            onClick = {
                onEvent(AddEditTransactionEvent.SetEditTransactionType(TransactionType.TRANSFER))
                onEvent(AddEditTransactionEvent.CloseContextMenu)
                onEvent(AddEditTransactionEvent.ResetCalculator)
            },
        )
        if (!state.scheduledTransaction) {
            DropdownMenuItem(
                text = {
                    Text(
                        stringResource(AppText.new_refund_transaction),
                        style = Typography.labelLarge,
                    )
                },
                onClick = {
                    onEvent(AddEditTransactionEvent.SetEditTransactionType(TransactionType.REFUND))
                    onEvent(AddEditTransactionEvent.CloseContextMenu)
                    onEvent(AddEditTransactionEvent.ResetCalculator)
                },
            )
            DropdownMenuItem(
                text = {
                    Text(
                        stringResource(AppText.new_correction_transaction),
                        style = Typography.labelLarge,
                    )
                },
                onClick = {
                    onEvent(AddEditTransactionEvent.SetEditTransactionType(TransactionType.CORRECTION))
                    onEvent(AddEditTransactionEvent.CloseContextMenu)
                    onEvent(AddEditTransactionEvent.ResetCalculator)
                },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
@Preview(showBackground = true)
fun AddTransactionScreenContentPreview() {
    WhereIsMyMoneyTheme {
        AddTransactionScreenContent(
            state = AddEditTransactionState(
                amount = "123456${DECIMAL_SEPARATOR}19",
                transactionType = TransactionType.EXPENSE,
                sourceAccount = Account(
                    1,
                    "N26 Main",
                    Currency.getInstance("EUR"),
                    AccountType.CURRENT,
                    BigDecimal.ZERO,
                    BigDecimal.ZERO,
                    BigDecimal.ZERO,
                    LocalDateTime.now(),
                    null,
                    false,
                    1,
                    2,
                    DEFAULT_ACCOUNT_ICON_NAME,
                    -35388679388135424,
                ),
                targetAccount = Account(1, "N26 Main", Currency.getInstance("EUR"), AccountType.CURRENT),
                comment = "Test comment",
                scheduledTransaction = false,
                parentCategory = Category(
                    name = "Home",
                    position = 1,
                    iconName = "ic_exp_home",
                    colorLong = Color.Yellow.toColorLong(),
                ),
                childCategory = Category(
                    name = "Utilities",
                    position = 5,
                    iconName = "ic_exp_electrical_services",
                    colorLong = Color.DarkGray.toColorLong(),
                ),
                childCategories = listOf(
                    Category(
                        name = "Food",
                        position = 4,
                        iconName = "ic_exp_grocery",
                        colorLong = Color.Gray.toColorLong(),
                    ),
                    Category(
                        name = "Utilities",
                        position = 5,
                        iconName = "ic_exp_electrical_services",
                        colorLong = Color.DarkGray.toColorLong(),
                    ),
                    Category(
                        name = "Restaurants",
                        position = 6,
                        iconName = "ic_exp_restaurant",
                        colorLong = Color.Magenta.toColorLong(),
                    ),
                    Category(
                        name = "Travel",
                        position = 7,
                        iconName = "ic_exp_travel_luggage_and_bags",
                        colorLong = Color.Blue.toColorLong(),
                    ),
                    Category(
                        name = "Pet",
                        position = 8,
                        iconName = "ic_exp_pets",
                        colorLong = Color.Green.toColorLong(),
                    ),
                ),
            ),
            onEvent = {},
            navigateUp = { true },
        )
    }
}
