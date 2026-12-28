package ru.glockapps.whereismymoney.model.notifications

import android.app.Notification
import android.os.Process
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.glockapps.whereismymoney.model.database.entities.BankChannel
import ru.glockapps.whereismymoney.testing.DatabaseTest
import java.util.Currency
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class NotificationQueueTest : DatabaseTest() {
    private val dao get() = db.bankNotificationDao()

    @Suppress("DEPRECATION")
    private fun sbn(text: String, posted: Long, eventTime: Long = posted, tag: String = "tag", source: String = "bank") = StatusBarNotification(
        source, source, 1, tag, Process.myUid(), Process.myPid(), 0,
        Notification().apply {
            `when` = POSTED + eventTime
            extras.putCharSequence(Notification.EXTRA_TEXT, text)
        },
        Process.myUserHandle(), POSTED + posted,
    )

    private suspend fun TestScope.queue(scope: CoroutineScope = this): NotificationQueue {
        insertAccount(1, currency = Currency.getInstance("RUB"))
        assertTrue(dao.saveChannel(BankChannel(name = "Pay", pattern = "*9890 Оплата \$MERCHANT: \$AMOUNT RUB", accountId = 1)))
        db.settingsDao().updateImportNotifications(true)
        val importer = BankNotificationImporter(db)
        return NotificationQueue(scope) { importer.receive(*it.toTypedArray()) }
    }

    private suspend fun merchants() = dao.pending().first().map { it.draft?.merchant }.sortedBy { it }

    @Test
    fun `a code that follows a payment within ten seconds does not repeat the payment`() = dbTest {
        val queue = queue()
        queue.add(sbn(A, 0))
        advanceTimeBy(5.seconds)
        queue.add(sbn("$A\n$CODE", 5000))
        advanceTimeBy(4999.milliseconds)
        assertTrue(merchants().isEmpty())
        advanceUntilIdle()
        assertEquals(listOf("MTS"), merchants())
    }

    @Test
    fun `payments that replace each other in one notification are all imported`() = dbTest {
        val queue = queue()
        queue.add(sbn(A, 0))
        queue.add(sbn(B, 3000))
        queue.add(sbn(CODE, 6000))
        advanceUntilIdle()
        assertEquals(listOf("MTS", "OZON"), merchants())
    }

    @Test
    fun `quick updates are imported once even if they come in the wrong order`() = dbTest {
        val queue = queue()
        queue.add(sbn("$A\n$B", 50))
        queue.add(sbn(A, 0))
        advanceUntilIdle()
        assertEquals(listOf("MTS", "OZON"), merchants())
    }

    @Test
    fun `the same text counts again only with a new time`() = dbTest {
        val queue = queue()
        queue.add(sbn(A, 0))
        queue.add(sbn(A, 1000, eventTime = 0))
        advanceUntilIdle()
        assertEquals(listOf("MTS"), merchants())
        queue.add(sbn(A, 60_000))
        queue.add(sbn(A, 63_000))
        advanceUntilIdle()
        assertEquals(listOf("MTS", "MTS", "MTS"), merchants())
    }

    @Test
    fun `a payment that came together with a code is not repeated by later updates`() = dbTest {
        val queue = queue()
        val sameTime = listOf("$A\n$CODE", "$A\nКод 5678", A, "$A\n$CODE\n$B", "$A\n$B").map { it to 5000L }
        val newTime = listOf("$A\n$CODE\n$B", "$A\n$B").map { it to HOUR }
        (sameTime + newTime).forEachIndexed { index, (text, eventTime) ->
            val before = merchants()
            queue.add(sbn(A, 0, tag = "$index"))
            queue.add(sbn("$A\n$CODE", 5000, tag = "$index"))
            advanceUntilIdle()
            queue.add(sbn(text, HOUR, eventTime, tag = "$index"))
            advanceUntilIdle()
            val expected = listOf("MTS") + listOf("OZON").filter { it in text }
            assertEquals("$text at $eventTime", (before + expected).sortedBy { it }, merchants())
        }
    }

    @Test
    fun `a line added to a payment still helps to choose its category`() = dbTest {
        val queue = queue()
        insertCategory(10)
        assertTrue(db.notificationRuleDao().save(null, "супермаркет", 10, null))
        queue.add(sbn(A, 0))
        queue.add(sbn("$A\nСупермаркет", 2000))
        advanceUntilIdle()
        assertEquals(10, dao.pending().first().single().draft?.suggestedCategoryId)
    }

    @Test
    fun `different notifications wait separately`() = dbTest {
        val queue = queue()
        queue.add(sbn(A, 0, tag = "first"))
        advanceTimeBy(6.seconds)
        queue.add(sbn(B, 6000, tag = "second"))
        advanceTimeBy(5.seconds)
        assertEquals(listOf("MTS"), merchants())
        advanceUntilIdle()
        assertEquals(listOf("MTS", "OZON"), merchants())
    }

    @Test
    fun `a stopped queue forgets the waiting versions and works again`() = dbTest {
        val scope = CoroutineScope(coroutineContext + Job())
        val queue = queue(scope)
        queue.add(sbn(A, 0))
        advanceTimeBy(5.seconds)
        scope.coroutineContext.cancelChildren()
        queue.clear()
        advanceUntilIdle()
        assertTrue(merchants().isEmpty())
        queue.add(sbn(B, 20_000))
        advanceUntilIdle()
        assertEquals(listOf("OZON"), merchants())
    }

    @Test
    fun `a failed import does not stop the queue`() = dbTest {
        val imported = mutableListOf<Int>()
        val queue = NotificationQueue(this) {
            imported += it.size
            if (imported.size == 1) error("Database is busy")
        }
        queue.add(sbn(A, 0))
        queue.add(sbn(B, 0))
        advanceUntilIdle()
        queue.add(sbn(A, 20_000))
        advanceUntilIdle()
        assertEquals(listOf(2, 1), imported)
    }

    private companion object {
        const val POSTED = 1_798_000_000_000L
        const val HOUR = 3_600_000L
        const val A = "*9890 Оплата MTS: 5RUB 22.12 15:59 Доступно 100RUB"
        const val B = "*9890 Оплата OZON: 9RUB 22.12 16:10 Доступно 91RUB"
        const val CODE = "Код 1234"
    }
}
