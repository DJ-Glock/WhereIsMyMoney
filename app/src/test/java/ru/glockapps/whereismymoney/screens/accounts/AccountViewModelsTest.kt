package ru.glockapps.whereismymoney.screens.accounts

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceUntilIdle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.glockapps.whereismymoney.model.database.entities.ScheduledTransaction
import ru.glockapps.whereismymoney.model.database.entities.Transaction
import ru.glockapps.whereismymoney.model.enums.transaction.TransactionType
import ru.glockapps.whereismymoney.model.services.modules.DatabaseService
import ru.glockapps.whereismymoney.screens.accounts.addedit.AddEditAccountEvent
import ru.glockapps.whereismymoney.screens.accounts.addedit.AddEditAccountViewModel
import ru.glockapps.whereismymoney.screens.accounts.view.AccountEvent
import ru.glockapps.whereismymoney.screens.accounts.view.AccountsViewModel
import ru.glockapps.whereismymoney.testing.DatabaseTest
import java.util.Currency
import ru.glockapps.whereismymoney.R.string as AppText

class AccountViewModelsTest : DatabaseTest() {

    private suspend fun allAccounts() = db.accountDao().selectAllAccounts().first()

    // region AddEditAccountViewModel

    @Test
    fun `account without name is not saved`() = dbTest {
        val viewModel = AddEditAccountViewModel(db)
        keepCollecting(viewModel.state)

        viewModel.onEvent(AddEditAccountEvent.SaveAccount { true })
        advanceUntilIdle()

        assertEquals(AppText.accounts_add_account_name_empty, lastSnackbarResource())
        assertTrue(allAccounts().isEmpty())
    }

    @Test
    fun `new account is stored with initial balance at the end of its group`() = dbTest {
        insertAccount(id = 1, position = 1)
        val viewModel = AddEditAccountViewModel(db)
        keepCollecting(viewModel.state)

        viewModel.onEvent(AddEditAccountEvent.SetName("  Wallet "))
        viewModel.onEvent(AddEditAccountEvent.SetBalance("150.5"))
        viewModel.onEvent(AddEditAccountEvent.SetCreditLimit("-500"))
        viewModel.onEvent(AddEditAccountEvent.SetCurrency(Currency.getInstance("USD")))
        advanceUntilIdle()
        viewModel.onEvent(AddEditAccountEvent.SaveAccount { true })
        advanceUntilIdle()

        val account = allAccounts().single { it.id != 1 }
        assertEquals("Wallet", account.name)
        assertEquals(150.5, account.initialBalance, 0.0)
        assertEquals(150.5, account.balance, 0.0)
        assertEquals(500.0, account.creditLimit, 0.0)
        assertEquals("USD", account.currency.currencyCode)
        assertEquals(2, account.position)
    }

    @Test
    fun `balance and credit limit with a comma are stored`() = dbTest {
        val viewModel = AddEditAccountViewModel(db)
        keepCollecting(viewModel.state)

        viewModel.onEvent(AddEditAccountEvent.SetName("Wallet"))
        viewModel.onEvent(AddEditAccountEvent.SetBalance("1,5"))
        viewModel.onEvent(AddEditAccountEvent.SetCreditLimit("500,25"))
        advanceUntilIdle()
        viewModel.onEvent(AddEditAccountEvent.SaveAccount { true })
        advanceUntilIdle()

        val account = allAccounts().single()
        assertEquals(1.5, account.balance, 0.0)
        assertEquals(500.25, account.creditLimit, 0.0)
    }

    @Test
    fun `editing account doesn't change its balance`() = dbTest {
        insertAccount(id = 1, balance = 80.0)
        val viewModel = AddEditAccountViewModel(db)
        keepCollecting(viewModel.state)
        viewModel.onEvent(AddEditAccountEvent.SetEditingAccount(1))
        advanceUntilIdle()

        viewModel.onEvent(AddEditAccountEvent.SetName("Renamed"))
        viewModel.onEvent(AddEditAccountEvent.SetBalance("999"))
        advanceUntilIdle()
        viewModel.onEvent(AddEditAccountEvent.SaveAccount { true })
        advanceUntilIdle()

        val account = db.accountDao().selectAccountByIdOnce(1)
        assertEquals("Renamed", account.name)
        assertEquals(80.0, account.balance, 0.0)
    }

    @Test
    fun `currency of account with transactions can't be changed`() = dbTest {
        insertAccount(id = 1)
        insertAccount(id = 2)
        insertAccount(id = 3)
        insertTransaction(Transaction(id = 1, accountId = 3, targetAccountId = 1, type = TransactionType.TRANSFER))
        insertScheduled(ScheduledTransaction(id = 1, accountId = 2))

        listOf(1, 2, 3).forEach { accountId ->
            val viewModel = AddEditAccountViewModel(db)
            keepCollecting(viewModel.state)
            viewModel.onEvent(AddEditAccountEvent.SetEditingAccount(accountId))
            advanceUntilIdle()
            assertTrue(viewModel.state.value.currencyLocked)

            viewModel.onEvent(AddEditAccountEvent.SetCurrency(Currency.getInstance("USD")))
            advanceUntilIdle()
            viewModel.onEvent(AddEditAccountEvent.SaveAccount { true })
            advanceUntilIdle()

            assertEquals("EUR", db.accountDao().selectAccountByIdOnce(accountId).currency.currencyCode)
        }
    }

    @Test
    fun `currency of account without transactions can be changed`() = dbTest {
        insertAccount(id = 1)
        val viewModel = AddEditAccountViewModel(db)
        keepCollecting(viewModel.state)
        viewModel.onEvent(AddEditAccountEvent.SetEditingAccount(1))
        advanceUntilIdle()

        viewModel.onEvent(AddEditAccountEvent.SetCurrency(Currency.getInstance("USD")))
        advanceUntilIdle()
        viewModel.onEvent(AddEditAccountEvent.SaveAccount { true })
        advanceUntilIdle()

        assertEquals("USD", db.accountDao().selectAccountByIdOnce(1).currency.currencyCode)
    }

    @Test
    fun `double tap on save creates one account`() = dbTest {
        val viewModel = AddEditAccountViewModel(db)
        keepCollecting(viewModel.state)
        viewModel.onEvent(AddEditAccountEvent.SetName("Wallet"))
        advanceUntilIdle()

        viewModel.onEvent(AddEditAccountEvent.SaveAccount { true })
        viewModel.onEvent(AddEditAccountEvent.SaveAccount { true })
        advanceUntilIdle()

        assertEquals(1, allAccounts().size)
    }

    // endregion

    // region AccountsViewModel

    @Test
    fun `reordering accounts renumbers them even with gaps and duplicates in positions`() = dbTest {
        val first = insertAccount(id = 1, position = 2)
        val second = insertAccount(id = 2, position = 2)
        val third = insertAccount(id = 3, position = 7)
        val viewModel = AccountsViewModel(db)
        keepCollecting(viewModel.state)

        viewModel.onEvent(AccountEvent.ReorderAccounts(listOf(third, first, second)))
        advanceUntilIdle()

        assertEquals(2, db.accountDao().selectAccountByIdOnce(1).position)
        assertEquals(3, db.accountDao().selectAccountByIdOnce(2).position)
        assertEquals(1, db.accountDao().selectAccountByIdOnce(3).position)
    }

    @Test
    fun `default group keeps its position and state when the database is opened again`() = dbTest {
        val group = db.accountGroupDao().selectGroupByIdOnce(0)
        db.accountGroupDao().update(group.copy(position = 5, minimized = true))

        DatabaseService.DefaultRowsCallback.onOpen(db.openHelper.writableDatabase)

        val reopened = db.accountGroupDao().selectGroupByIdOnce(0)
        assertEquals(5, reopened.position)
        assertTrue(reopened.minimized)
    }

    @Test
    fun `settings and default group exist on the very first read`() = dbTest {
        assertEquals(1, db.settingsDao().selectSettings().first().id)
        assertEquals(listOf(0), db.accountGroupDao().selectAccountGroupsOnce().map { it.id })
    }

    @Test
    fun `archiving account closes it and renumbers the others`() = dbTest {
        val first = insertAccount(id = 1, position = 1)
        insertAccount(id = 2, position = 2)
        insertAccount(id = 3, position = 3)
        val viewModel = AccountsViewModel(db)
        keepCollecting(viewModel.state)

        viewModel.onEvent(AccountEvent.ReceivedArchiveAccountConfirmation(first))
        advanceUntilIdle()

        assertNotNull(db.accountDao().selectAccountByIdOnce(1).closeTime)
        assertEquals(1, db.accountDao().selectAccountByIdOnce(2).position)
        assertEquals(2, db.accountDao().selectAccountByIdOnce(3).position)
    }

    @Test
    fun `removing account deletes it and renumbers the others`() = dbTest {
        insertAccount(id = 1, position = 1)
        val second = insertAccount(id = 2, position = 2)
        insertAccount(id = 3, position = 3)
        val viewModel = AccountsViewModel(db)
        keepCollecting(viewModel.state)

        viewModel.onEvent(AccountEvent.ReceivedRemoveAccountConfirmation(second))
        advanceUntilIdle()

        assertEquals(listOf(1, 3), allAccounts().map { it.id })
        assertEquals(2, db.accountDao().selectAccountByIdOnce(3).position)
    }

    @Test
    fun `total balance converts currencies and skips hidden accounts`() = dbTest {
        insertAccount(id = 1, balance = 100.0)
        insertAccount(id = 2, balance = 50.0, currency = Currency.getInstance("USD"))
        insertAccount(id = 3, balance = 1000.0, hidden = true)
        db.fxRateDao().insert(
            ru.glockapps.whereismymoney.model.database.entities.FxRate(
                baseCcy = Currency.getInstance("USD"),
                targetCcy = Currency.getInstance("EUR"),
                rate = 0.9,
            )
        )
        val viewModel = AccountsViewModel(db)
        keepCollecting(viewModel.state)

        assertEquals(145.0, viewModel.state.value.totalBalance, 0.001)
    }

    // endregion
}
