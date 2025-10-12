package ru.glockapps.whereismymoney.screens.transactions.add

import android.annotation.SuppressLint
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import ru.glockapps.cafemanager.common.models.currency.PriceCurrency
import ru.glockapps.cafemanager.common.models.currency.PriceCurrency.DECIMAL_SEPARATOR
import ru.glockapps.cafemanager.common.models.currency.PriceCurrency.DEFAULT_CURRENCY
import ru.glockapps.whereismymoney.common.composable.BasicToolbar
import ru.glockapps.whereismymoney.common.composable.TimePickerDialog
import ru.glockapps.whereismymoney.common.models.date.DateConverter.SHORT_DATE_FORMATTER
import ru.glockapps.whereismymoney.common.models.date.DateConverter.TIME_FORMATTER
import ru.glockapps.whereismymoney.common.models.date.DateConverter.IS_24_HOURS_LOCALE
import ru.glockapps.whereismymoney.common.theme.Typography
import ru.glockapps.whereismymoney.common.theme.WhereIsMyMoneyTheme
import ru.glockapps.whereismymoney.main.getResourceId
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
import ru.glockapps.whereismymoney.model.enums.transaction.TransactionType
import ru.glockapps.whereismymoney.screens.categories.CategoriesPopup
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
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
    viewModel: AddTransactionViewModel = hiltViewModel()
) {
    val state: AddTransactionState by viewModel.state.collectAsState()
    var viewLoaded by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (!viewLoaded) {
            transactionType?.let { viewModel.onEvent(AddTransactionEvent.SetTransactionType(it)) }
            categoryId?.let {
                viewModel.onEvent(AddTransactionEvent.SetSelectedCategoryId(it))
                viewModel.onEvent(AddTransactionEvent.OpenSourceAccountPopup)
            }
            accountId?.let {
                viewModel.onEvent(AddTransactionEvent.SetSourceAccountId(it))

                when (transactionType) {
                    TransactionType.EXPENSE, TransactionType.REFUND, TransactionType.INCOME -> {
                        viewModel.onEvent(AddTransactionEvent.OpenCategoriesPopup)
                    }

                    TransactionType.TRANSFER -> {
                        viewModel.onEvent(AddTransactionEvent.OpenTargetAccountPopup)
                    }

                    else -> {}
                }
            }
            viewLoaded = true
        }
    }

    val navigateUp = { navController.navigateUp() }

    AddTransactionScreenContent(state, viewModel::onEvent, navigateUp)
}

@SuppressLint("UnusedMaterial3ScaffoldPaddingParameter", "DiscouragedApi")
@Composable
@ExperimentalMaterial3Api
fun AddTransactionScreenContent(
    state: AddTransactionState,
    onEvent: (AddTransactionEvent) -> Unit,
    navigateUp: () -> Boolean
) {
    val focusManager = LocalFocusManager.current

    Scaffold {
        Column(modifier = Modifier.fillMaxSize()) {
            val title = when (state.transactionType) {
                TransactionType.INCOME -> AppText.new_income_transaction
                TransactionType.EXPENSE -> AppText.new_expense_transaction
                TransactionType.TRANSFER -> AppText.new_transfer_transaction
                TransactionType.REFUND -> AppText.new_refund_transaction
                TransactionType.CORRECTION -> AppText.new_correction_transaction
            }

            BasicToolbar(title = title, actions = {
                val iconId = when (state.transactionType) {
                    TransactionType.INCOME -> AppIcon.ic_btn_income
                    TransactionType.EXPENSE -> AppIcon.ic_btn_expense
                    TransactionType.TRANSFER -> AppIcon.ic_btn_transfer
                    TransactionType.REFUND -> AppIcon.ic_btn_income
                    TransactionType.CORRECTION -> AppIcon.ic_btn_correction
                }

                Row {
                    Box(
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .combinedClickable(
                                onClick = { onEvent(AddTransactionEvent.SwitchTransactionType) },
                                onLongClick = { onEvent(AddTransactionEvent.OpenContextMenu) }
                            )
                    ) {
                        Icon(painterResource(iconId), modifier = Modifier.size(32.dp), contentDescription = "")
                    }

                    if (state.showingContextMenu) {
                        AddTransactionContextMenu(state, onEvent)
                    }
                }
            })

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .background(colorScheme.background),
                verticalArrangement = Arrangement.Bottom
            ) {
                HorizontalDivider(color = colorScheme.primary)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth(0.5f)) {
                        AccountBox(
                            account = state.sourceAccount,
                            focusManager = focusManager,
                            onEvent = { onEvent(AddTransactionEvent.OpenSourceAccountPopup) })
                    }

                    VerticalDivider(color = colorScheme.primary)

                    Column(modifier = Modifier.fillMaxWidth()) {
                        when (state.transactionType) {
                            TransactionType.EXPENSE, TransactionType.INCOME, TransactionType.REFUND -> {
                                CategoryBox(
                                    transactionType = state.transactionType,
                                    category = state.selectedCategory,
                                    focusManager = focusManager,
                                    onEvent = onEvent
                                )
                            }

                            TransactionType.TRANSFER -> {
                                AccountBox(
                                    account = state.targetAccount,
                                    focusManager = focusManager,
                                    onEvent = { onEvent(AddTransactionEvent.OpenTargetAccountPopup) }
                                )
                            }

                            TransactionType.CORRECTION -> {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(colorScheme.background)
                                ) { }
                            }
                        }
                    }
                }

                if ((state.transactionType == TransactionType.EXPENSE ||
                        state.transactionType == TransactionType.INCOME ||
                        state.transactionType == TransactionType.REFUND)
                    && state.childCategories.isNotEmpty()
                ) {
                    ChildCategoriesBox(
                        selectedChildCategory = state.selectedChildCategory,
                        childCategories = state.childCategories,
                        onEvent = onEvent,
                        focusManager,
                    )
                }

                if (state.transactionType == TransactionType.TRANSFER) {
                    HorizontalDivider(color = colorScheme.primary)
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .height(50.dp)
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

                val focusColor =
                    if (!state.enteringTargetAmount) colorScheme.surfaceContainer else colorScheme.background
                Row(
                    modifier = Modifier
                        .height(50.dp)
                        .fillMaxWidth()
                        .background(focusColor)
                        .clickable(onClick = {
                            onEvent(AddTransactionEvent.SelectAmount)
                            focusManager.clearFocus()
                        }),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        val currencySymbol = state.sourceAccount?.currency?.symbol ?: DEFAULT_CURRENCY.symbol
                        val calculationText = "${state.calcOperand} ${state.calcOperation}"
                        val priceAndCurrency = PriceCurrency.formatPrice(price = state.amount, symbol = currencySymbol)
                        val textFormatted = "$calculationText $priceAndCurrency".replace(".", DECIMAL_SEPARATOR)

                        Text(text = textFormatted, style = Typography.titleLarge, maxLines = 1)
                    }
                }
                HorizontalDivider(color = colorScheme.primary)

                if (state.transactionType == TransactionType.TRANSFER &&
                    state.sourceAccount != null &&
                    state.targetAccount != null &&
                    state.sourceAccount.currency != state.targetAccount.currency
                ) {
                    val focusColor =
                        if (state.enteringTargetAmount) colorScheme.surfaceContainer else colorScheme.background
                    Row(
                        modifier = Modifier
                            .height(50.dp)
                            .fillMaxWidth()
                            .background(focusColor)
                            .clickable(onClick = {
                                onEvent(AddTransactionEvent.SelectTargetAmount)
                                focusManager.clearFocus()
                            }),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val currencySymbol = state.targetAccount.currency.symbol ?: DEFAULT_CURRENCY.symbol
                        val textFormatted =
                            PriceCurrency.formatPrice(price = state.targetAmount, symbol = currencySymbol)
                        Text(text = textFormatted, style = Typography.titleLarge, maxLines = 1)
                    }
                    HorizontalDivider(color = colorScheme.primary)
                }

                Row(
                    modifier = Modifier
                        .height(50.dp)
                        .fillMaxWidth()
                        .background(colorScheme.inversePrimary),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextField(
                        modifier = Modifier.fillMaxWidth(),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = colorScheme.background,
                            unfocusedContainerColor = colorScheme.background
                        ),
                        placeholder = {
                            Text(
                                text = stringResource(AppText.note),
                                modifier = Modifier.fillMaxWidth(),
                                textAlign = TextAlign.Center,
                                style = Typography.titleSmall.copy(
                                    textAlign = TextAlign.Center,
                                    fontStyle = FontStyle.Italic
                                )
                            )
                        },
                        value = state.comment,
                        singleLine = true,
                        textStyle = Typography.titleMedium.copy(
                            textAlign = TextAlign.Center,
                            fontStyle = FontStyle.Italic
                        ),
                        onValueChange = {
                            onEvent(AddTransactionEvent.SetNote(it))
                        },
                        keyboardOptions = KeyboardOptions.Default.copy(capitalization = KeyboardCapitalization.Sentences)
                    )
                }

                HorizontalDivider(color = colorScheme.primary)

                Row(
                    modifier = Modifier
                        .height(50.dp)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val dateText = SHORT_DATE_FORMATTER.format(state.dateTime.toLocalDate())
                    Text(
                        text = dateText,
                        style = Typography.titleMedium,
                        maxLines = 1,
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .clickable(
                                onClick = {
                                    onEvent(AddTransactionEvent.OpenDatePicker)
                                }
                            ))

                    val timeText = TIME_FORMATTER.format(state.dateTime)
                    Text(
                        text = timeText,
                        style = Typography.titleMedium,
                        maxLines = 1,
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .clickable(
                                onClick = {
                                    onEvent(AddTransactionEvent.OpenTimePicker)
                                }
                            ))
                }
                HorizontalDivider(color = colorScheme.primary)

                Column(modifier = Modifier.padding(top = 2.dp)) {
                    val lines = when (state.transactionType) {
                        TransactionType.CORRECTION -> listOf(
                            listOf("7", "8", "9", BACKSPACE_SYMBOL),
                            listOf("4", "5", "6", ""),
                            listOf("1", "2", "3", CLOSE_SYMBOL),
                            listOf(MINUS_SYMBOL, "0", DECIMAL_SEPARATOR, ENTER_SYMBOL)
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

                if (state.choosingSourceAccount) {
                    AccountsPopup(
                        onDismiss = { onEvent(AddTransactionEvent.CloseAccountsPopup) },
                        accounts = state.groupsAndAccounts,
                        accountToSkip = state.targetAccount,
                    ) { selectedAccountId ->
                        onEvent(AddTransactionEvent.SetSourceAccountId(selectedAccountId))
                        onEvent(AddTransactionEvent.CloseAccountsPopup)
                    }
                }

                if (state.choosingTargetAccount) {
                    AccountsPopup(
                        onDismiss = { onEvent(AddTransactionEvent.CloseAccountsPopup) },
                        accounts = state.groupsAndAccounts,
                        accountToSkip = state.sourceAccount,
                    ) { selectedAccountId ->
                        onEvent(AddTransactionEvent.SetTargetAccountId(selectedAccountId))
                        onEvent(AddTransactionEvent.CloseAccountsPopup)
                        onEvent(AddTransactionEvent.SelectAmount)
                    }
                }

                if (state.showingCategoriesPopup) {
                    CategoriesPopup(
                        onDismiss = { onEvent(AddTransactionEvent.CloseCategoriesPopup) },
                        categories = state.categoriesToChoose,
                        categoryType = state.categoryType
                    ) {
                        onEvent(AddTransactionEvent.SetSelectedCategoryId(it))
                        onEvent(AddTransactionEvent.CloseCategoriesPopup)
                    }
                }

                if (state.showingDatePicker) {
                    val datePickerState =
                        rememberDatePickerState(initialSelectedDateMillis = Instant.now().toEpochMilli())

                    DatePickerDialog(
                        onDismissRequest = { onEvent(AddTransactionEvent.CloseDatePicker) },
                        confirmButton = {
                            TextButton(onClick = {
                                val instantDate = Instant.ofEpochMilli(
                                    datePickerState.selectedDateMillis ?: Instant.now().toEpochMilli()
                                )
                                val date = LocalDate.ofInstant(instantDate, ZoneId.systemDefault())
                                val time = LocalTime.now()
                                val dateTime = LocalDateTime.of(date, time)

                                onEvent(AddTransactionEvent.SetDateTime(dateTime))
                                onEvent(AddTransactionEvent.CloseDatePicker)
                            }) {
                                Text(stringResource(AppText.ok))
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { onEvent(AddTransactionEvent.CloseDatePicker) }) {
                                Text(stringResource(AppText.cancel))
                            }
                        }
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
                        onDismiss = { onEvent(AddTransactionEvent.CloseTimePicker) },
                        onConfirm = {
                            val time = LocalTime.of(timePickerState.hour, timePickerState.minute)
                            val date = state.dateTime.toLocalDate()
                            val dateTime = LocalDateTime.of(date, time)
                            onEvent(AddTransactionEvent.SetDateTime(dateTime))
                            onEvent(AddTransactionEvent.CloseTimePicker)
                        }
                    ) {
                        TimePicker(
                            state = timePickerState,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CalculatorRow(
    values: List<String>,
    onEvent: (AddTransactionEvent) -> Unit,
    focusManager: FocusManager,
    navigateUp: () -> Boolean,
    transactionType: TransactionType
) {
    Row {
        values.forEach { value ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(70.dp)
                    .background(colorScheme.background)
                    .combinedClickable(
                        onClick = {
                            focusManager.clearFocus()
                            when (value) {
                                BACKSPACE_SYMBOL -> onEvent(AddTransactionEvent.PressBackspaceButton)
                                CLOSE_SYMBOL -> navigateUp()
                                ENTER_SYMBOL -> onEvent(AddTransactionEvent.SaveTransaction(navigateUp))
                                DECIMAL_SEPARATOR -> onEvent(AddTransactionEvent.PressDecimalSeparatorButton)
                                DIVIDE_SYMBOL -> {
                                    onEvent(AddTransactionEvent.PressDivideButton)
                                }

                                MULTIPLY_SYMBOL -> {
                                    onEvent(AddTransactionEvent.PressMultiplyButton)
                                }

                                MINUS_SYMBOL -> {
                                    when (transactionType) {
                                        TransactionType.CORRECTION -> onEvent(AddTransactionEvent.PressNegativeButton)
                                        else -> {
                                            onEvent(AddTransactionEvent.PressMinusButton)
                                        }
                                    }
                                }

                                PLUS_SYMBOL -> {
                                    onEvent(AddTransactionEvent.PressPlusButton)
                                }

                                EQUALS_SYMBOL -> {
                                    onEvent(AddTransactionEvent.PressEqualsButton)
                                }

                                else -> onEvent(AddTransactionEvent.PressNumericButton(value))
                            }
                        },
                        onLongClick = {
                            when (value) {
                                BACKSPACE_SYMBOL -> {
                                    onEvent(AddTransactionEvent.ResetCalculator)
                                }

                                else -> {}
                            }
                        }
                    )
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
                }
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
                    contentAlignment = Alignment.Center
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
                    contentAlignment = Alignment.Center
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
    onEvent: (AddTransactionEvent) -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(colorScheme.background)
            .clickable(
                onClick = {
                    focusManager.clearFocus()
                    onEvent(AddTransactionEvent.OpenCategoriesPopup)
                }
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
                    contentAlignment = Alignment.Center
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
                    contentAlignment = Alignment.Center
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
                }
            ),
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (account != null) {
                val symbol = account.currency.symbol
                val amount = PriceCurrency.formatPrice(account.balance, symbol)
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
    onEvent: (AddTransactionEvent) -> Unit,
    focusManager: FocusManager,
) {
    HorizontalDivider(color = colorScheme.primary)
    Row(
        Modifier
            .background(colorScheme.background)
            .fillMaxWidth()
            .height(50.dp)
            .padding(4.dp)
    ) {
        LazyHorizontalGrid(GridCells.Adaptive(120.dp)) {
            items(childCategories) { childCategory ->
                val cardColors = when (selectedChildCategory == childCategory) {
                    true -> CardDefaults.cardColors(containerColor = colorScheme.primary)
                    else -> CardDefaults.cardColors(containerColor = colorScheme.primaryContainer)
                }

                Card(
                    modifier = Modifier.padding(horizontal = 2.dp),
                    colors = cardColors
                ) {
                    Row(
                        modifier = Modifier
                            .padding(2.dp)
                            .fillMaxHeight()
                            .clickable {
                                focusManager.clearFocus()
                                onEvent(AddTransactionEvent.SetChildCategory(childCategory))
                            },
                        verticalAlignment = Alignment.CenterVertically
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
                            contentAlignment = Alignment.Center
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
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AddTransactionContextMenu(state: AddTransactionState, onEvent: (AddTransactionEvent) -> Unit) {
    DropdownMenu(
        expanded = state.showingContextMenu,
        onDismissRequest = { onEvent(AddTransactionEvent.CloseContextMenu) },
    ) {
        DropdownMenuItem(
            text = {
                Text(
                    stringResource(AppText.new_income_transaction),
                    style = Typography.labelLarge,
                )
            },
            onClick = {
                onEvent(AddTransactionEvent.SetTransactionType(TransactionType.INCOME))
                onEvent(AddTransactionEvent.CloseContextMenu)
                onEvent(AddTransactionEvent.ResetCalculator)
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
                onEvent(AddTransactionEvent.SetTransactionType(TransactionType.EXPENSE))
                onEvent(AddTransactionEvent.CloseContextMenu)
                onEvent(AddTransactionEvent.ResetCalculator)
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
                onEvent(AddTransactionEvent.SetTransactionType(TransactionType.TRANSFER))
                onEvent(AddTransactionEvent.CloseContextMenu)
                onEvent(AddTransactionEvent.ResetCalculator)
            },
        )
        DropdownMenuItem(
            text = {
                Text(
                    stringResource(AppText.new_refund_transaction),
                    style = Typography.labelLarge,
                )
            },
            onClick = {
                onEvent(AddTransactionEvent.SetTransactionType(TransactionType.REFUND))
                onEvent(AddTransactionEvent.CloseContextMenu)
                onEvent(AddTransactionEvent.ResetCalculator)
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
                onEvent(AddTransactionEvent.SetTransactionType(TransactionType.CORRECTION))
                onEvent(AddTransactionEvent.CloseContextMenu)
                onEvent(AddTransactionEvent.ResetCalculator)
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
@Preview(showBackground = true)
fun AddTransactionScreenContentPreview() {
    WhereIsMyMoneyTheme {
        AddTransactionScreenContent(
            state = AddTransactionState(
                transactionType = TransactionType.EXPENSE,
                sourceAccount = Account(
                    1, "N26 Main", Currency.getInstance("EUR"), AccountType.CURRENT, 0.0, 0.0, 0.0,
                    LocalDateTime.now(), null, false, 1, 2, DEFAULT_ACCOUNT_ICON_NAME, -35388679388135424,
                ),
                targetAccount = Account(1, "N26 Main", Currency.getInstance("EUR"), AccountType.CURRENT),
                selectedCategory = Category(
                    name = "Home",
                    position = 1,
                    iconName = "ic_exp_home",
                    colorLong = Color.Yellow.toColorLong()
                ),
                selectedChildCategory = Category(
                    name = "Utilities",
                    position = 5,
                    iconName = "ic_exp_electrical_services",
                    colorLong = Color.DarkGray.toColorLong()
                ),
                childCategories = listOf(
                    Category(
                        name = "Food",
                        position = 4,
                        iconName = "ic_exp_grocery",
                        colorLong = Color.Gray.toColorLong()
                    ),
                    Category(
                        name = "Utilities",
                        position = 5,
                        iconName = "ic_exp_electrical_services",
                        colorLong = Color.DarkGray.toColorLong()
                    ),
                    Category(
                        name = "Restaurants",
                        position = 6,
                        iconName = "ic_exp_restaurant",
                        colorLong = Color.Magenta.toColorLong()
                    ),
                    Category(
                        name = "Travel",
                        position = 7,
                        iconName = "ic_exp_travel_luggage_and_bags",
                        colorLong = Color.Blue.toColorLong()
                    ),
                    Category(
                        name = "Pet",
                        position = 8,
                        iconName = "ic_exp_pets",
                        colorLong = Color.Green.toColorLong()
                    ),
                )
            ),
            onEvent = {},
            navigateUp = { true }
        )
    }
}
