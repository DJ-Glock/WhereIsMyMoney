package ru.glockapps.whereismymoney.model.notifications

import android.app.Notification
import android.os.Bundle
import android.os.Process
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.glockapps.whereismymoney.model.database.entities.BankChannel
import ru.glockapps.whereismymoney.model.enums.transaction.TransactionType
import ru.glockapps.whereismymoney.testing.DatabaseTest
import java.util.Currency

@OptIn(ExperimentalCoroutinesApi::class)
class SmsImportTest : DatabaseTest() {
    private val dao get() = db.bankNotificationDao()

    @Suppress("DEPRECATION")
    private fun sbn(text: String, posted: Long, messages: List<Pair<String, Long>> = emptyList()) = StatusBarNotification(
        "sms.app", "sms.app", 1, null, Process.myUid(), Process.myPid(), 0,
        Notification().apply {
            `when` = posted
            extras.putCharSequence(Notification.EXTRA_TEXT, text)
            val bundles = messages.map { (body, time) ->
                Bundle().apply {
                    putCharSequence("text", body)
                    putLong("time", time)
                }
            }
            if (bundles.isNotEmpty()) extras.putParcelableArray(Notification.EXTRA_MESSAGES, bundles.toTypedArray())
        },
        Process.myUserHandle(), posted,
    )

    private suspend fun importer(notifications: Boolean = true, sms: Boolean = true): BankNotificationImporter {
        insertAccount(1, currency = Currency.getInstance("RUB"))
        assertTrue(dao.saveChannel(BankChannel(name = "Pay", pattern = "*9890 Оплата \$MERCHANT: \$AMOUNT RUB .*", accountId = 1)))
        db.settingsDao().updateImportNotifications(notifications)
        db.settingsDao().updateImportSms(sms)
        return BankNotificationImporter(db)
    }

    private suspend fun BankNotificationImporter.sms(text: String, now: Long) = receiveSms("MTS-Bank", text, now - 2000, now)

    private suspend fun pending() = dao.pending().first()

    @Test
    fun `SMS and notification share a transfer channel and create one draft`() = dbTest {
        val importer = importer()
        insertAccount(2, currency = Currency.getInstance("RUB"))
        assertTrue(dao.saveChannel(dao.channels().single().copy(type = TransactionType.TRANSFER, targetAccountId = 2)))
        assertEquals(listOf(DraftImport.ADDED), importer.sms(A, NOW))
        importer.receive(sbn(A, NOW + 500))
        val draft = requireNotNull(pending().single().draft)
        assertEquals(TransactionType.TRANSFER, draft.type)
        assertEquals(2, draft.targetAccountId)
        assertTrue(transactions().isEmpty())
    }

    @Test
    fun `each import source has its own switch`() = dbTest {
        val importer = importer(notifications = false)
        importer.receive(sbn(A, NOW))
        assertTrue(pending().isEmpty())
        assertEquals(listOf(DraftImport.ADDED), importer.sms(A, NOW))
        assertEquals("PAY.MTS.RU", pending().single().draft?.merchant)
        db.settingsDao().updateImportSms(false)
        db.settingsDao().updateImportNotifications(true)
        assertEquals(listOf(DraftImport.PAUSED), importer.sms(B, NOW))
        importer.receive(sbn(B, NOW))
        assertEquals(2, pending().size)
        assertEquals(false, db.settingsDao().selectSettingsOnce().importSms)
    }

    @Test
    fun `unrelated messages are ignored`() = dbTest {
        assertTrue(importer().sms("Код 1234. Никому не сообщайте", NOW).isEmpty())
        assertTrue(pending().isEmpty())
    }

    @Test
    fun `the same message from both sources creates one draft in either order`() = dbTest {
        val importer = importer()
        importer.sms(A, NOW)
        importer.receive(sbn(A.replace(" ", "\u00A0"), NOW + 500))
        assertEquals(1, pending().size)
        importer.receive(sbn(B, NOW + 60_000))
        assertEquals(listOf(DraftImport.DUPLICATE), importer.sms(B, NOW + 60_500))
        importer.receive(sbn("$A\n$B", NOW + 61_000))
        assertEquals(2, pending().size)
    }

    @Test
    fun `equal texts of separate payments are all imported`() = dbTest {
        val importer = importer()
        importer.sms(A, NOW)
        importer.receive(sbn(A, NOW + 500))
        importer.sms(A, NOW + 60_000)
        importer.receive(sbn(A, NOW + 60_500))
        assertEquals(2, pending().size)
        importer.receive(sbn(B, NOW + 90_000))
        importer.sms(B, NOW + 90_500)
        importer.sms(B, NOW + 120_000)
        assertEquals(4, pending().size)
    }

    @Test
    fun `the same text without an SMS at that time is a new payment`() = dbTest {
        val importer = importer()
        importer.sms(A, NOW)
        importer.receive(sbn(A, NOW + 500))
        importer.receive(sbn(A, NOW + 11 * MINUTE))
        assertEquals(2, pending().size)
        db.settingsDao().updateImportSms(false)
        importer.receive(sbn(A, NOW + DAY))
        assertEquals(3, pending().size)
    }

    @Test
    fun `an unread message from an SMS is recognized when another one joins it later`() = dbTest {
        val importer = importer()
        importer.sms(A, NOW)
        importer.receive(sbn(A, NOW + 500))
        importer.sms(B, NOW + 60 * MINUTE)
        importer.receive(sbn("$A\n$B", NOW + 60 * MINUTE + 500))
        assertEquals(2, pending().size)
    }

    @Test
    fun `a code below the message in its notification does not hide that it came from an SMS`() = dbTest {
        val importer = importer()
        importer.sms(A, NOW)
        importer.receive(sbn(A, NOW + 500), sbn("$A\nКод 1234", NOW + 4000))
        assertEquals(1, pending().size)
    }

    @Test
    fun `an old SMS that a conversation still shows is not imported again`() = dbTest {
        val importer = importer(notifications = false)
        importer.sms(A, NOW)
        dao.finish(pending().single().id)
        db.settingsDao().updateImportNotifications(true)
        importer.receive(sbn(B, NOW + 8 * DAY, listOf(A to NOW - 1000, B to NOW + 8 * DAY)))
        assertEquals(listOf("YANDEX"), pending().map { it.draft?.merchant })
    }

    @Test
    fun `a dismissed message is not restored by its notification`() = dbTest {
        val importer = importer()
        importer.sms(A, NOW)
        dao.finish(pending().single().id)
        importer.receive(sbn(A, NOW + 500))
        assertTrue(pending().isEmpty())
    }

    private companion object {
        const val NOW = 1_798_000_000_000L
        const val MINUTE = 60_000L
        const val DAY = 1440 * MINUTE
        const val A = "*9890 Оплата PAY.MTS.RU: 5RUB 22.12 15:59 Доступно 38123.49RUB"
        const val B = "*9890 Оплата YANDEX: 7.50RUB 22.12 16:10 Доступно 38115.99RUB"
    }
}
