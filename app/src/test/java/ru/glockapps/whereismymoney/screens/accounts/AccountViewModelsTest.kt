package ru.glockapps.whereismymoney.screens.accounts

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceUntilIdle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.annotation.Config
import ru.glockapps.whereismymoney.common.composable.countryOptions
import ru.glockapps.whereismymoney.common.composable.groupCountryOptions
import ru.glockapps.whereismymoney.model.database.entities.ScheduledTransaction
import ru.glockapps.whereismymoney.model.database.entities.Transaction
import ru.glockapps.whereismymoney.model.enums.account.AccountType
import ru.glockapps.whereismymoney.model.enums.transaction.TransactionType
import ru.glockapps.whereismymoney.model.services.modules.DatabaseService
import ru.glockapps.whereismymoney.screens.accounts.addedit.AddEditAccountEvent
import ru.glockapps.whereismymoney.screens.accounts.addedit.AddEditAccountViewModel
import ru.glockapps.whereismymoney.screens.accounts.view.AccountEvent
import ru.glockapps.whereismymoney.screens.accounts.view.AccountsViewModel
import ru.glockapps.whereismymoney.testing.DatabaseTest
import ru.glockapps.whereismymoney.testing.assertDecimalsEqual
import java.math.BigDecimal
import java.time.LocalDateTime
import java.util.Currency
import java.util.Locale
import ru.glockapps.whereismymoney.R.string as AppText

@OptIn(ExperimentalCoroutinesApi::class)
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
        assertNull(account.countryCode)
        assertDecimalsEqual(BigDecimal("150.5"), account.initialBalance)
        assertDecimalsEqual(BigDecimal("150.5"), account.balance)
        assertDecimalsEqual(BigDecimal("500"), account.creditLimit)
        assertEquals("USD", account.currency.currencyCode)
        assertEquals(2, account.position)
    }

    @Test
    fun `country code is saved loaded and cleared`() = dbTest {
        val creator = AddEditAccountViewModel(db)
        keepCollecting(creator.state)
        creator.onEvent(AddEditAccountEvent.SetName("Wallet"))
        creator.onEvent(AddEditAccountEvent.SetCountry("DE"))
        advanceUntilIdle()
        creator.onEvent(AddEditAccountEvent.SaveAccount { true })
        advanceUntilIdle()

        val account = allAccounts().single()
        assertEquals("DE", account.countryCode)
        val editor = AddEditAccountViewModel(db)
        keepCollecting(editor.state)
        editor.onEvent(AddEditAccountEvent.SetEditingAccount(account.id))
        advanceUntilIdle()
        assertEquals("DE", editor.state.value.countryCode)

        editor.onEvent(AddEditAccountEvent.SetCountry(null))
        advanceUntilIdle()
        editor.onEvent(AddEditAccountEvent.SaveAccount { true })
        advanceUntilIdle()
        assertNull(allAccounts().single().countryCode)
    }

    @Test
    fun `country names follow the app language while ISO codes stay the same`() {
        val english = countryOptions(Locale.ENGLISH, "Not set")
        val russian = countryOptions(Locale.forLanguageTag("ru"), "Не задана")
        val ukrainian = countryOptions(Locale.forLanguageTag("uk-UA"), "Не вказано")
        val german = countryOptions(Locale.GERMANY, "Nicht festgelegt")
        val spanish = countryOptions(Locale.forLanguageTag("es-ES"), "Sin seleccionar")

        assertEquals("Not set", english.first().key)
        assertEquals("Не задана", russian.first().key)
        assertEquals("Germany", english.single { it.value == "DE" }.key)
        assertEquals("Германия", russian.single { it.value == "DE" }.key)
        assertEquals("Не вказано", ukrainian.first().key)
        assertEquals("Німеччина", ukrainian.single { it.value == "DE" }.key)
        assertEquals("Nicht festgelegt", german.first().key)
        assertEquals("Deutschland", german.single { it.value == "DE" }.key)
        assertEquals("Sin seleccionar", spanish.first().key)
        assertEquals("Alemania", spanish.single { it.value == "DE" }.key)
        for (options in listOf(english, russian, ukrainian, german, spanish)) {
            assertEquals(Locale.getISOCountries().toSet(), options.drop(1).map { it.value }.toSet())
        }
    }

    @Test
    fun `country menu groups saved countries once including hidden and archived accounts`() = dbTest {
        val viewModel = AddEditAccountViewModel(db)
        keepCollecting(viewModel.state)
        val countries = countryOptions(Locale.ENGLISH, "Not set")
        fun menu() = groupCountryOptions(countries, viewModel.state.value.usedCountryCodes)

        insertAccount(id = 1)
        advanceUntilIdle()
        assertNull(menu().dividerBeforeIndex)

        val first = insertAccount(id = 2)
        val second = insertAccount(id = 3)
        val archived = insertAccount(id = 4)
        val hidden = insertAccount(id = 5, hidden = true)
        db.accountDao().update(
            listOf(
                first.copy(countryCode = "US"),
                second.copy(countryCode = "US"),
                archived.copy(countryCode = "DE", closeTime = LocalDateTime.now()),
                hidden.copy(countryCode = "FR"),
            )
        )
        advanceUntilIdle()

        val grouped = menu()
        assertEquals(4, grouped.dividerBeforeIndex)
        assertEquals(listOf("", "FR", "DE", "US"), grouped.options.take(4).map { it.value })
        assertEquals(countries.filterNot { it.value in listOf("", "FR", "DE", "US") }, grouped.options.drop(4))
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
        assertDecimalsEqual(BigDecimal("1.5"), account.balance)
        assertDecimalsEqual(BigDecimal("500.25"), account.creditLimit)
    }

    @Test
    @Config(qualifiers = "de-rDE")
    fun `editing a credit account shows decimal commas and preserves amounts on save`() = dbTest {
        val account = insertAccount(id = 1, balance = BigDecimal("-1234.56"))
            .copy(type = AccountType.CREDIT, creditLimit = BigDecimal("2500.75"))
        db.accountDao().update(account)
        val viewModel = AddEditAccountViewModel(db)
        keepCollecting(viewModel.state)
        viewModel.onEvent(AddEditAccountEvent.SetEditingAccount(account.id))
        advanceUntilIdle()

        assertTrue(viewModel.state.value.editingAccount)
        assertEquals("-1234,56", viewModel.state.value.balance)
        assertEquals("2500,75", viewModel.state.value.creditLimit)

        viewModel.onEvent(AddEditAccountEvent.SaveAccount { true })
        advanceUntilIdle()
        val saved = db.accountDao().selectAccountByIdOnce(account.id)
        assertDecimalsEqual(account.balance, saved.balance)
        assertDecimalsEqual(account.creditLimit, saved.creditLimit)
    }

    @Test
    fun `editing account doesn't change its balance`() = dbTest {
        insertAccount(id = 1, balance = BigDecimal("80"))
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
        assertDecimalsEqual(BigDecimal("80"), account.balance)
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
        insertAccount(id = 1, balance = BigDecimal("100"))
        insertAccount(id = 2, balance = BigDecimal("50"), currency = Currency.getInstance("USD"))
        insertAccount(id = 3, balance = BigDecimal("1000"), hidden = true)
        db.fxRateDao().insert(
            ru.glockapps.whereismymoney.model.database.entities.FxRate(
                baseCcy = Currency.getInstance("USD"),
                targetCcy = Currency.getInstance("EUR"),
                rate = BigDecimal("0.9"),
            )
        )
        val viewModel = AccountsViewModel(db)
        keepCollecting(viewModel.state)

        assertDecimalsEqual(BigDecimal("145"), viewModel.state.value.totalBalance)
    }

    // endregion
}
