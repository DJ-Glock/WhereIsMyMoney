package ru.glockapps.whereismymoney.screens.transaction.add

import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import ru.glockapps.whereismymoney.main.WhereIsMyMoneyViewModel
import ru.glockapps.whereismymoney.model.database.AppDatabase
import javax.inject.Inject

@HiltViewModel
class AddTransactionViewModel @Inject constructor(appDatabase: AppDatabase) : WhereIsMyMoneyViewModel() {
    private val categoryDao = appDatabase.categoryDao()
    private val accountDao = appDatabase.accountDao()

    private val _state = MutableStateFlow(AddTransactionState())
    val state = _state

    fun onEvent(event: AddTransactionEvent) {
        when (event) {
            AddTransactionEvent.OpenContextMenu -> TODO()
            AddTransactionEvent.SwitchTransactionType -> TODO()
        }
    }
}
