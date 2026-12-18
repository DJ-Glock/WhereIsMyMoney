package ru.glockapps.whereismymoney.testing

import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import ru.glockapps.whereismymoney.common.models.currency.PriceFormatter.DEFAULT_CURRENCY
import ru.glockapps.whereismymoney.common.snackbar.SnackbarManager
import ru.glockapps.whereismymoney.common.snackbar.SnackbarMessage
import ru.glockapps.whereismymoney.model.database.AppDatabase
import ru.glockapps.whereismymoney.model.database.entities.Account
import ru.glockapps.whereismymoney.model.database.entities.Category
import ru.glockapps.whereismymoney.model.database.entities.ScheduledTransaction
import ru.glockapps.whereismymoney.model.database.entities.Transaction
import ru.glockapps.whereismymoney.model.enums.category.CategoryType
import ru.glockapps.whereismymoney.model.services.modules.DatabaseService
import java.math.BigDecimal
import java.util.Currency

/**
 * Base class for ViewModel tests: real Room DAOs on an in-memory database (Robolectric).
 * Room and viewModelScope share one test scheduler, so all database work runs deterministically:
 * call [advanceUntilIdle] after sending events to let pending database work and flow updates finish.
 */
@RunWith(RobolectricTestRunner::class)
abstract class DatabaseTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    protected lateinit var db: AppDatabase
    protected open val queryCallback: RoomDatabase.QueryCallback? = null

    @Before
    fun createDatabase() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryCoroutineContext(mainDispatcherRule.dispatcher)
            .apply {
                this@DatabaseTest.queryCallback?.let { setQueryCallback(mainDispatcherRule.dispatcher, it) }
            }
            .addCallback(DatabaseService.DefaultRowsCallback)
            .build()

        SnackbarManager.clearSnackbarState()
    }

    @After
    fun closeDatabase() {
        db.close()
    }

    protected fun dbTest(block: suspend TestScope.() -> Unit) = runTest(mainDispatcherRule.dispatcher) {
        block()
        advanceUntilIdle()
    }

    /** ViewModel states use WhileSubscribed, so they are calculated only while collected */
    protected fun TestScope.keepCollecting(flow: Flow<*>) {
        backgroundScope.launch { flow.collect {} }
        advanceUntilIdle()
    }

    protected suspend fun insertAccount(
        id: Int,
        balance: BigDecimal = BigDecimal.ZERO,
        currency: Currency = DEFAULT_CURRENCY,
        groupId: Int = 0,
        position: Int = id,
        hidden: Boolean = false,
    ): Account {
        db.accountDao().insert(
            Account(
                id = id,
                name = "Account $id",
                currency = currency,
                initialBalance = balance,
                balance = balance,
                groupId = groupId,
                position = position,
                hidden = hidden,
            ),
        )
        return db.accountDao().selectAccountByIdOnce(id)
    }

    protected suspend fun insertCategory(
        id: Int,
        type: CategoryType = CategoryType.EXPENSE,
        parentCategoryId: Int? = null,
        position: Int = id,
    ): Category {
        db.categoryDao().insert(
            Category(
                id = id,
                name = "Category $id",
                type = type,
                parentCategoryId = parentCategoryId,
                position = position,
            ),
        )
        return db.categoryDao().selectCategoryByIdOnce(id)
    }

    protected suspend fun insertTransaction(transaction: Transaction): Transaction {
        db.transactionDao().insert(transaction)
        return db.transactionDao().selectTransactionByIdOnce(transaction.id)
    }

    protected suspend fun insertScheduled(transaction: ScheduledTransaction): ScheduledTransaction {
        db.scheduledTransactionDao().insert(transaction)
        return db.scheduledTransactionDao().selectTransactionByIdOnce(transaction.id)
    }

    protected suspend fun balanceOf(accountId: Int): BigDecimal =
        db.accountDao().selectAccountByIdOnce(accountId).balance

    protected suspend fun transactions(): List<Transaction> = db.transactionDao().selectTransactions(null, null).first()

    protected suspend fun scheduledTransactions(): List<ScheduledTransaction> =
        db.scheduledTransactionDao().selectAllTransactionsOnce()

    /** String resource of the last snackbar shown, null if none */
    protected fun lastSnackbarResource(): Int? =
        (SnackbarManager.snackbarMessages.value as? SnackbarMessage.ResourceSnackbar)?.message
}
