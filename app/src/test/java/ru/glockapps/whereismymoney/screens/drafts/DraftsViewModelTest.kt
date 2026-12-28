package ru.glockapps.whereismymoney.screens.drafts

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.glockapps.whereismymoney.model.database.entities.BankChannel
import ru.glockapps.whereismymoney.model.database.entities.BankDraft
import ru.glockapps.whereismymoney.model.database.entities.BankNotification
import ru.glockapps.whereismymoney.model.enums.transaction.TransactionType
import ru.glockapps.whereismymoney.model.notifications.BankNotificationScanner
import ru.glockapps.whereismymoney.model.notifications.NotificationScan
import ru.glockapps.whereismymoney.testing.DatabaseTest
import java.math.BigDecimal
import java.time.LocalDateTime
import java.util.Currency
import ru.glockapps.whereismymoney.R.string as AppText

@OptIn(ExperimentalCoroutinesApi::class)
class DraftsViewModelTest : DatabaseTest() {
    @Test
    fun `drafts from different sources and currencies are ordered and dismissed independently`() = dbTest {
        val eur = insertAccount(1, currency = Currency.getInstance("EUR"))
        val usd = insertAccount(2, currency = Currency.getInstance("USD"))
        val dao = db.bankNotificationDao()
        val date = LocalDateTime.of(2026, 12, 22, 14, 30)
        val first = BankNotification(
            "first", "bank.a", date,
            BankDraft(eur.id, TransactionType.EXPENSE, BigDecimal.TEN, eur.currency, "Shop"),
        )
        val second = BankNotification(
            "second", "bank.b", date.plusMinutes(1),
            BankDraft(usd.id, TransactionType.REFUND, BigDecimal.ONE, usd.currency, "Market"),
        )
        dao.insert(first)
        dao.insert(second)
        dao.insert(first.copy(id = "receipt", draft = null))
        val vm = DraftsViewModel(db, emptySet())
        keepCollecting(vm.state)
        assertEquals(listOf("second", "first"), vm.state.value.pending.map { it.id })
        assertEquals(usd.id, vm.state.value.accountFor(second)?.id)
        vm.dismiss(first.id)
        vm.refresh()
        advanceUntilIdle()
        assertEquals(NotificationScan.Paused, vm.state.value.scan)
        assertEquals("second", vm.state.value.pending.single().id)
        db.accountDao().update(usd.copy(currency = eur.currency))
        advanceUntilIdle()
        assertNull(vm.state.value.accountFor(second))
        assertTrue(transactions().isEmpty())
    }

    @Test
    fun `the hint promises new SMS only when they can be imported`() = dbTest {
        val dao = db.bankNotificationDao()
        val account = insertAccount(1)
        val vm = DraftsViewModel(db, emptySet())
        keepCollecting(vm.state)
        fun hint(smsAccess: Boolean = true) = vm.state.value.pausedHint(smsAccess)
        assertEquals(AppText.drafts_paused, hint())

        db.settingsDao().updateImportSms(true)
        advanceUntilIdle()
        assertEquals(AppText.sms_no_channel, hint())
        assertEquals(AppText.sms_access_needed, hint(smsAccess = false))

        assertTrue(dao.saveChannel(BankChannel(name = "Card", pattern = "Paid \$AMOUNT EUR", accountId = 1)))
        advanceUntilIdle()
        assertEquals(AppText.drafts_sms_only, hint())
        assertEquals(AppText.sms_access_needed, hint(smsAccess = false))

        db.accountDao().update(account.copy(closeTime = LocalDateTime.now()))
        advanceUntilIdle()
        assertEquals(AppText.sms_no_channel, hint())

        db.settingsDao().updateImportNotifications(true)
        advanceUntilIdle()
        assertEquals(AppText.drafts_paused, hint())
    }

    @Test
    fun `refresh combines enabled sources and reports partial failures without inflating totals`() = dbTest {
        val vm = DraftsViewModel(
            db,
            setOf(
                BankNotificationScanner { NotificationScan.Result(added = 2, duplicates = 1) },
                BankNotificationScanner { NotificationScan.Paused },
                BankNotificationScanner { error("Unavailable") },
                BankNotificationScanner { NotificationScan.Result(added = 1, unrecognized = 2, errors = 1) },
            ),
        )
        keepCollecting(vm.state)
        vm.refresh()
        advanceUntilIdle()
        val result = vm.state.value.scan as NotificationScan.Result
        assertEquals(7, result.total)
        assertEquals(3, result.added)
        assertEquals(1, result.duplicates)
        assertEquals(2, result.unrecognized)
        assertEquals(1, result.errors)
        assertTrue(result.partial)
    }
}
