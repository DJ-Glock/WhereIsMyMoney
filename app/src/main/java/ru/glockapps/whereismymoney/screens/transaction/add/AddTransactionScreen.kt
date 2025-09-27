package ru.glockapps.whereismymoney.screens.transaction.add

import android.annotation.SuppressLint
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import ru.glockapps.whereismymoney.common.composable.BasicToolbar
import ru.glockapps.whereismymoney.common.theme.WhereIsMyMoneyTheme
import ru.glockapps.whereismymoney.main.RoutingNames
import ru.glockapps.whereismymoney.model.enums.transaction.TransactionType
import ru.glockapps.whereismymoney.R.drawable as AppIcon
import ru.glockapps.whereismymoney.R.string as AppText

@Composable
@ExperimentalMaterial3Api
fun AddTransactionScreen(navController: NavController, viewModel: AddTransactionViewModel = hiltViewModel()) {
    val state: AddTransactionState by viewModel.state.collectAsState()
    AddTransactionScreenContent(state, viewModel::onEvent)
}

@SuppressLint("UnusedMaterial3ScaffoldPaddingParameter", "DiscouragedApi")
@Composable
@ExperimentalMaterial3Api
fun AddTransactionScreenContent(
    state: AddTransactionState,
    onEvent: (AddTransactionEvent) -> Unit,
) {
    Scaffold {
        Column(modifier = Modifier.fillMaxSize()) {
            Column {
                val title = when (state.transactionType) {
                    TransactionType.INCOME -> AppText.new_income_transaction
                    TransactionType.EXPENSE -> AppText.new_expense_transaction
                    TransactionType.TRANSFER -> AppText.new_transfer_transaction
                    TransactionType.CORRECTION -> AppText.new_correction_transaction
                }

                BasicToolbar(title = title, actions = {
                    val iconId = when (state.transactionType) {
                        TransactionType.INCOME -> AppIcon.ic_btn_income
                        TransactionType.EXPENSE -> AppIcon.ic_btn_expense
                        TransactionType.TRANSFER -> AppIcon.ic_btn_transfer
                        TransactionType.CORRECTION -> AppIcon.ic_btn_correction
                    }

                    IconButton(
                        onClick = { onEvent(AddTransactionEvent.SwitchTransactionType) },
                        modifier = Modifier.combinedClickable(
                            onClick = { },
                            onLongClick = {
                                onEvent(AddTransactionEvent.OpenContextMenu)
                            }
                        ),
                    ) {
                        Icon(painterResource(iconId), contentDescription = "")
                    }
                })
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
@Preview(showBackground = true)
fun AddTransactionScreenContentPreview() {
    WhereIsMyMoneyTheme {
        AddTransactionScreenContent(
            state = AddTransactionState(),
            onEvent = {},
        )
    }
}
