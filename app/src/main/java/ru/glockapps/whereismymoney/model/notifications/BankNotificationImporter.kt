package ru.glockapps.whereismymoney.model.notifications

import android.service.notification.StatusBarNotification
import androidx.room.withTransaction
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import ru.glockapps.whereismymoney.model.database.AppDatabase
import ru.glockapps.whereismymoney.model.database.entities.ActiveBankChannel
import ru.glockapps.whereismymoney.model.database.entities.BankNotification
import java.security.MessageDigest
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.Base64
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.absoluteValue
import kotlin.time.Duration.Companion.seconds

internal typealias NotificationReader = suspend () -> List<StatusBarNotification>?

@Singleton
class BankNotificationImporter @Inject constructor(private val database: AppDatabase) {
    private val dao = database.bankNotificationDao()
    private val readers = MutableStateFlow<NotificationReader?>(null)

    // Reuse compiled expressions while the ordered rules and account currencies are unchanged.
    private var cachedParsers = emptyList<BankNotificationParser>()

    @Synchronized
    private fun parsersFor(channels: List<ActiveBankChannel>): List<BankNotificationParser> {
        if (cachedParsers.size != channels.size || channels.indices.any { cachedParsers[it].source != channels[it] }) {
            cachedParsers = channels.map(::BankNotificationParser)
        }
        return cachedParsers
    }

    internal fun connect(reader: NotificationReader) {
        readers.value = reader
    }

    internal fun disconnect(reader: NotificationReader) {
        readers.compareAndSet(reader, null)
    }

    /** [versions] of one notification that came one after another. */
    suspend fun receive(vararg versions: StatusBarNotification) {
        val channels = dao.activeChannels()
        if (channels.isEmpty()) return
        val parsers = parsersFor(channels)
        val contents = mutableListOf<NotificationContent>()
        for (version in versions.filter { it.isImportCandidate() }.sortedBy { it.postTime }) contents += parsers.read(version).cutBy(contents)
        contents.forEachIndexed { index, content ->
            // An update usually shows the earlier messages again next to a new one.
            if (contents.drop(index + 1).none { content.isRepeatedIn(it) }) importContent(content)
        }
    }

    /** [time] is when the network accepted the message. It can be wrong or missing. */
    internal suspend fun receiveSms(sender: String, body: String, time: Long, now: Long = System.currentTimeMillis()): List<DraftImport> {
        val channels = dao.activeChannels(sms = true)
        if (channels.isEmpty()) return listOf(DraftImport.PAUSED)
        val messages = parsersFor(channels).recognize(body)
        return database.withTransaction {
            messages.mapIndexed { index, message ->
                val notified = receiptId(NOTIFICATION, message.text)
                val id = receiptId(SMS, sender, time, message.text, index)
                if (dao.byId(notified)?.postedAt?.isAfter(now.toLocal().minusMinutes(DELIVERY_MINUTES)) == true) {
                    // The messaging app was faster. The next equal message is a new payment.
                    dao.forget(notified)
                    DraftImport.DUPLICATE
                } else {
                    val postedAt = (time.takeIf { it in 1..now } ?: now).toLocal()
                    database.importBankDraft(id, SMS, message, postedAt, sms = true).also {
                        if (it == DraftImport.ADDED) dao.upsert(BankNotification(receiptId(SMS, message.text), SMS, now.toLocal(), null))
                    }
                }
            }
        }
    }

    suspend fun scan(requestRebind: () -> Unit): NotificationScan {
        val channels = dao.activeChannels()
        if (channels.isEmpty()) return NotificationScan.Paused
        val reader = readers.value ?: run {
            requestRebind()
            val connected = withTimeoutOrNull(5.seconds) { readers.filterNotNull().first() }
                ?: return NotificationScan.Disconnected
            if (dao.activeChannels() != channels) return NotificationScan.Paused
            if (readers.value !== connected) return NotificationScan.Disconnected
            connected
        }
        val notifications = reader() ?: return NotificationScan.Disconnected
        if (readers.value !== reader) return NotificationScan.Disconnected
        val parsers = parsersFor(channels)
        var result = NotificationScan.Result()
        for (sbn in notifications) {
            if (!sbn.isImportCandidate()) continue
            if (readers.value !== reader) return NotificationScan.Disconnected
            if (dao.activeChannels() != channels) return NotificationScan.Paused
            result = try {
                val imports = importContent(parsers.read(sbn))
                if (DraftImport.PAUSED in imports) return NotificationScan.Paused
                result.copy(
                    added = result.added + imports.count { it == DraftImport.ADDED },
                    duplicates = result.duplicates + imports.count { it == DraftImport.DUPLICATE },
                    unrecognized = result.unrecognized + imports.count { it == DraftImport.UNRECOGNIZED },
                )
            } catch (e: CancellationException) {
                throw e
            } catch (_: RuntimeException) {
                result.copy(errors = result.errors + 1)
            }
        }
        return result
    }

    private suspend fun importContent(content: NotificationContent): List<DraftImport> = with(content) {
        when {
            dated.isNotEmpty() -> database.withTransaction { importDated(sbn, dated) }
            undated.size == 1 -> database.withTransaction { listOf(importSingle(sbn, undated.single())) }
            undated.isNotEmpty() -> database.withTransaction { importJoined(sbn, undated) }
            else -> listOf(DraftImport.UNRECOGNIZED)
        }
    }

    private suspend fun importDated(sbn: StatusBarNotification, messages: List<Pair<Long, RecognizedMessage>>): List<DraftImport> {
        val sameTime = HashMap<Long, Int>()
        return messages.map { (timestamp, message) ->
            val time = timestamp.takeIf { it > 0 } ?: sbn.eventTime()
            val index = sameTime.merge(time, 1, Int::plus)!! - 1
            val id = if (index == 0) receiptId(sbn.key, time) else receiptId(sbn.key, time, index)
            importMessage(id, sbn, message, timestamp.takeIf { it > 0 } ?: sbn.postTime)
        }
    }

    private suspend fun importSingle(sbn: StatusBarNotification, message: RecognizedMessage): DraftImport {
        val id = messageId(sbn, message)
        val known = dao.byId(id) != null
        val result = importMessage(id, sbn, message)
        if (!known && result != DraftImport.PAUSED) {
            // An update of this notification can repeat the message next to a new one.
            var copy = 0
            while (isRecent(textId(sbn, message.text, copy), sbn)) copy++
            remember(textId(sbn, message.text, copy), sbn)
        }
        return result
    }

    private suspend fun importJoined(sbn: StatusBarNotification, messages: List<RecognizedMessage>): List<DraftImport> {
        val copies = HashMap<String, Int>()
        return messages.map { message ->
            val copy = copies.merge(message.text, 1, Int::plus)!! - 1
            val id = messageId(sbn, message, copy)
            val known = dao.byId(id) != null
            if (!known && message.texts.any { isRecent(textId(sbn, it, copy), sbn) }) {
                // The same event can be delivered again with only this message.
                dao.insert(BankNotification(id, sbn.packageName, sbn.postTime.toLocal(), null))
                DraftImport.DUPLICATE
            } else {
                importMessage(id, sbn, message).also { if (!known && it != DraftImport.PAUSED) remember(textId(sbn, message.text, copy), sbn) }
            }
        }
    }

    /**
     * An app can show another payment without changing the time of the notification, so the text counts too. A changed text of the same payment
     * gives an extra draft, but it is visible, unlike a lost payment.
     */
    private suspend fun messageId(sbn: StatusBarNotification, message: RecognizedMessage, copy: Int = 0): String {
        val ids = message.texts.map { receiptId(sbn.key, sbn.eventTime(), it, copy) }
        return ids.firstOrNull { dao.byId(it) != null } ?: ids.first()
    }

    private suspend fun importMessage(id: String, sbn: StatusBarNotification, message: RecognizedMessage, time: Long = sbn.postTime): DraftImport {
        if (dao.byId(id) == null && isFromSms(message, time, sbn.eventTime(), sbn.postTime)) {
            // Already imported directly from the SMS. Remember the notification in case it stays in the shade.
            dao.insert(BankNotification(id, sbn.packageName, sbn.postTime.toLocal(), null))
            return DraftImport.DUPLICATE
        }
        return database.importBankDraft(id, sbn.packageName, message, time.toLocal()).also {
            if (it == DraftImport.ADDED) remember(receiptId(NOTIFICATION, message.text), sbn)
        }
    }

    private fun textId(sbn: StatusBarNotification, text: String, copy: Int) = receiptId(sbn.key, "text", text, copy)

    // Unrelated lines below a known message do not make it new.
    private val RecognizedMessage.texts: List<String> get() = listOf(text) + beginnings

    /** The SMS and its notification come almost together. The same text at another time is a new payment. */
    private suspend fun isFromSms(message: RecognizedMessage, vararg times: Long): Boolean {
        val received = dao.byId(receiptId(SMS, message.text))?.postedAt ?: return false
        return times.any { ChronoUnit.MINUTES.between(received, it.toLocal()).absoluteValue < DELIVERY_MINUTES }
    }

    // Banks can send the same text again for a later payment, so an old receipt does not count.
    private suspend fun isRecent(id: String, sbn: StatusBarNotification): Boolean =
        dao.byId(id)?.postedAt?.isAfter(sbn.postTime.toLocal().minusDays(REPEAT_DAYS)) == true

    private suspend fun remember(id: String, sbn: StatusBarNotification) =
        dao.upsert(BankNotification(id, sbn.packageName, sbn.postTime.toLocal(), null))

    private fun Long.toLocal(): LocalDateTime = LocalDateTime.ofInstant(Instant.ofEpochMilli(this), ZoneId.systemDefault())

    // Updates can keep the original event time. The notification key can be reused for a later purchase.
    private fun StatusBarNotification.eventTime(): Long = notification.`when`.takeIf { it > 0 } ?: postTime

    private fun receiptId(vararg parts: Any): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(parts.joinToString("|").toByteArray())
        return Base64.getUrlEncoder().withoutPadding().encodeToString(digest)
    }

    private companion object {
        const val REPEAT_DAYS = 7L
        const val DELIVERY_MINUTES = 10L
        const val SMS = "sms"
        const val NOTIFICATION = "notification"
    }
}
