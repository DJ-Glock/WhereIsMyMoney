package ru.glockapps.whereismymoney.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ru.glockapps.whereismymoney.common.snackbar.SnackbarManager
import ru.glockapps.whereismymoney.common.snackbar.SnackbarMessage.Companion.toSnackbarMessage
import ru.glockapps.whereismymoney.model.database.AppDatabase
import java.util.logging.Logger
import javax.inject.Inject

@HiltViewModel
open class WhereIsMyMoneyViewModel @Inject constructor(appDatabase: AppDatabase) : ViewModel() {
    private val scheduledTransactionDao = appDatabase.scheduledTransactionDao()

    val scheduledTransactionsForTodayExist = scheduledTransactionDao.scheduledTransactionsForTodayExist()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    fun launchCatching(snackbar: Boolean = true, block: suspend CoroutineScope.() -> Unit) = viewModelScope.launch(
        CoroutineExceptionHandler { _, throwable ->
            if (snackbar) {
                SnackbarManager.showMessage(throwable.toSnackbarMessage())
            }
        },
        block = block,
    )

    @Suppress("Unused")
    companion object {
        private val logger = Logger.getLogger(this::class.java.name)
    }
}
