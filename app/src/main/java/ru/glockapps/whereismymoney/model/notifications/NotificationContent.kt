package ru.glockapps.whereismymoney.model.notifications

import android.app.Notification
import android.os.Parcelable
import android.service.notification.StatusBarNotification

/** Bank messages of a notification. In a conversation every message has its own time, otherwise they share one [text]. */
internal class NotificationContent(
    val sbn: StatusBarNotification,
    val dated: List<Pair<Long, RecognizedMessage>> = emptyList(),
    val undated: List<RecognizedMessage> = emptyList(),
    private val text: String = "",
) {
    /** [earlier] versions show where their messages end, so lines added below them later can be cut off. */
    fun cutBy(earlier: List<NotificationContent>): NotificationContent {
        val known = earlier.flatMap { content -> content.undated.map { it.text } }.toSet()
        val messages = undated.map { message ->
            val beginning = if (message.text in known) null else message.beginnings.firstOrNull { it in known }
            if (beginning == null) message else message.cutTo(beginning)
        }
        return NotificationContent(sbn, dated, messages, text)
    }

    /** The same text again can be a new payment, so only a version with something new repeats the messages of this one. */
    fun isRepeatedIn(later: NotificationContent): Boolean {
        if (undated.isEmpty() || text == later.text) return false
        val left = later.undated.mapTo(mutableListOf()) { it.text }
        return undated.all { message ->
            // An app can also add something to the text itself.
            val index = left.indexOfFirst { it == message.text || it.startsWith("${message.text} ") }
            if (index >= 0) left.removeAt(index)
            index >= 0
        }
    }
}

internal fun List<BankNotificationParser>.read(sbn: StatusBarNotification): NotificationContent {
    val extras = sbn.notification.extras ?: return NotificationContent(sbn)
    // The text fields may show only the latest message of a conversation.
    val dated = Notification.MessagingStyle.Message
        .getMessagesFromBundleArray(extras.getParcelableArray(Notification.EXTRA_MESSAGES, Parcelable::class.java))
        .flatMap { message -> recognize(message.text?.toString().orEmpty()).map { message.timestamp to it } }
    val fields = listOf(Notification.EXTRA_BIG_TEXT, Notification.EXTRA_TEXT, Notification.EXTRA_TITLE)
        .mapNotNull { extras.getCharSequence(it)?.toString() }.distinct().map { it to recognize(it) }
    val lines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES).orEmpty().filterNotNull().map { it.toString() }
    // The fields repeat each other, so use the most complete one, then the one matched by the highest channel.
    val (text, undated) = (fields + (lines.joinToString("\n") to lines.flatMap { recognize(it) }))
        .filter { (_, messages) -> messages.isNotEmpty() }
        .minWithOrNull(compareByDescending<Pair<String, List<RecognizedMessage>>> { it.second.size }.thenBy { it.second.first().order })
        ?: return NotificationContent(sbn, dated)
    return if (dated.size >= undated.size) NotificationContent(sbn, dated) else NotificationContent(sbn, undated = undated, text = text)
}
