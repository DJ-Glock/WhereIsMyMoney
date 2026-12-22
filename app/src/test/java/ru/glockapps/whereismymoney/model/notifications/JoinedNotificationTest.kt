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
import ru.glockapps.whereismymoney.model.database.entities.NotificationImportSettings
import ru.glockapps.whereismymoney.model.enums.transaction.TransactionType
import ru.glockapps.whereismymoney.testing.DatabaseTest
import java.util.Currency

@OptIn(ExperimentalCoroutinesApi::class)
class JoinedNotificationTest : DatabaseTest() {
    private val dao get() = db.bankNotificationDao()

    private fun sbn(
        text: String,
        posted: Long = POSTED,
        messages: List<Pair<String, Long>> = emptyList(),
        lines: List<String> = emptyList(),
        time: Long = posted,
    ): StatusBarNotification {
        val notification = Notification().apply {
            `when` = time
            extras.putCharSequence(Notification.EXTRA_TEXT, text)
            if (lines.isNotEmpty()) extras.putCharSequenceArray(Notification.EXTRA_TEXT_LINES, lines.toTypedArray<CharSequence>())
            if (messages.isNotEmpty()) {
                val bundles = messages.map { (body, time) ->
                    Bundle().apply {
                        putCharSequence("text", body)
                        putLong("time", time)
                    }
                }
                extras.putParcelableArray(Notification.EXTRA_MESSAGES, bundles.toTypedArray())
            }
        }
        @Suppress("DEPRECATION")
        return StatusBarNotification(
            "sms", "sms", 1, null, Process.myUid(), Process.myPid(), 0, notification, Process.myUserHandle(), posted,
        )
    }

    private suspend fun importer(): BankNotificationImporter {
        insertAccount(1, currency = Currency.getInstance("RUB"))
        val expense = BankChannel(name = "Pay", pattern = "*9890 Оплата \$MERCHANT: \$AMOUNT RUB .*", accountId = 1)
        assertTrue(dao.saveChannel(expense))
        assertTrue(
            dao.saveChannel(
                expense.copy(name = "In", type = TransactionType.INCOME, pattern = "*9890 Зачисление \$AMOUNT RUB .*"),
            ),
        )
        dao.setImport(NotificationImportSettings(enabled = true))
        return BankNotificationImporter(db)
    }

    private suspend fun amounts() = dao.pending().first().map { it.draft!!.amount.toPlainString() }.sorted()

    @Test
    fun `joined messages of different channels all become drafts once`() = dbTest {
        val importer = importer()
        for ((index, separator) in listOf("\n", " ", "\r\n\r\n").withIndex()) {
            val text = listOf(A, B, INCOME).joinToString(separator)
            importer.connect { listOf(sbn(text, POSTED + index)) }
            val expected = if (index == 0) NotificationScan.Result(added = 3) else NotificationScan.Result(duplicates = 3)
            assertEquals(expected, importer.scan {})
            assertEquals(NotificationScan.Result(duplicates = 3), importer.scan {})
        }
        assertEquals(listOf("100", "5", "7.50"), amounts())
        assertEquals(1, dao.pending().first().count { it.draft?.type == TransactionType.INCOME })
    }

    @Test
    fun `an update adds only the new message even after the first draft is dismissed`() = dbTest {
        val importer = importer()
        importer.receive(sbn(A))
        dao.finish(dao.pending().first().single().id)
        importer.receive(sbn("$A\n$B", POSTED + 1))
        assertEquals(listOf("7.50"), amounts())
        importer.receive(sbn(B, POSTED + 1))
        importer.receive(sbn("$A\n$B\n$INCOME", POSTED + 2))
        assertEquals(listOf("100", "7.50"), amounts())
    }

    @Test
    fun `equal messages are counted separately and an old receipt does not hide a new payment`() = dbTest {
        val importer = importer()
        importer.receive(sbn("$A\n$A"))
        assertEquals(listOf("5", "5"), amounts())
        importer.receive(sbn("$A\n$B", POSTED + 8 * 86_400_000L))
        assertEquals(listOf("5", "5", "5", "7.50"), amounts())
    }

    @Test
    fun `another payment under the same time is imported and neither is repeated`() = dbTest {
        val importer = importer()
        val versions = listOf(A, B).mapIndexed { index, text -> sbn(text, POSTED + index * HOUR, time = POSTED) }
        for (version in versions + versions) importer.receive(version)
        assertEquals(listOf("5", "7.50"), amounts())
        for (item in dao.pending().first()) dao.finish(item.id)
        for (version in versions) importer.receive(version)
        assertTrue(amounts().isEmpty())
    }

    @Test
    fun `lines added under the same time do not repeat a payment`() = dbTest {
        val importer = importer()
        val texts = listOf(A, "$A\nКод 1234", "$A\nКод 1234\nКод 5678", "$A\nКод 1234\n$B", "$B\nКод 1234")
        texts.forEachIndexed { index, text -> importer.receive(sbn(text, POSTED + index * HOUR, time = POSTED)) }
        assertEquals(listOf("5", "7.50"), amounts())
    }

    @Test
    fun `a message left from an update is not repeated`() = dbTest {
        val importer = importer()
        importer.receive(sbn(A))
        importer.receive(sbn("$A\n$B", POSTED + HOUR))
        importer.receive(sbn(A, POSTED + 2 * HOUR, time = POSTED + HOUR))
        importer.receive(sbn(B, POSTED + 3 * HOUR, time = POSTED + HOUR))
        assertEquals(listOf("5", "7.50"), amounts())
    }

    @Test
    fun `conversation messages keep their own time and are not repeated`() = dbTest {
        val importer = importer()
        importer.receive(sbn(A, POSTED, listOf(A to POSTED)))
        importer.receive(sbn(B, POSTED + 9, listOf(A to POSTED, "Код 1234" to POSTED + 3, B to POSTED + 5, INCOME to POSTED + 5)))
        importer.receive(sbn(B, POSTED + 9, listOf(A to POSTED, "Код 1234" to POSTED + 3, B to POSTED + 5, INCOME to POSTED + 5)))
        assertEquals(listOf("100", "5", "7.50"), amounts())
        assertEquals(2, dao.pending().first().map { it.postedAt }.distinct().size)
    }

    @Test
    fun `inbox lines are separate messages`() = dbTest {
        importer().receive(sbn("2 new messages", lines = listOf(A, "Код 1234", B)))
        assertEquals(listOf("5", "7.50"), amounts())
    }

    @Test
    fun `one message with line breaks stays one draft and unrelated lines are skipped`() = dbTest {
        val importer = importer()
        importer.receive(sbn(A.replace(" ", "\n")))
        assertEquals(listOf("5"), amounts())
        importer.receive(sbn("Код 1234\n$B\n*9890 Оплата отклонена", POSTED + 1))
        assertEquals(listOf("5", "7.50"), amounts())
        importer.receive(sbn("Напоминание: $INCOME", POSTED + 2))
        assertEquals(listOf("5", "7.50"), amounts())
    }

    private companion object {
        const val POSTED = 1_798_000_000_000L
        const val HOUR = 3_600_000L
        const val A = "*9890 Оплата PAY.MTS.RU: 5RUB 22.12 15:59 Доступно 38123.49RUB"
        const val B = "*9890 Оплата YANDEX: 7.50RUB 22.12 16:10 Доступно 38115.99RUB"
        const val INCOME = "*9890 Зачисление 100RUB 22.12 16:20 Доступно 38215.99RUB"
    }
}
