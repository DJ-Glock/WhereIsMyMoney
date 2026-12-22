package ru.glockapps.whereismymoney.model.notifications

import android.service.notification.StatusBarNotification
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.seconds

/**
 * Apps often update a notification several times in a row. Collects the versions that come within [DELAY] after the first one
 * and imports them together, so that a repeated message is not taken for a new payment.
 */
internal class NotificationQueue(private val scope: CoroutineScope, private val receive: suspend (List<StatusBarNotification>) -> Unit) {
    private val waiting = HashMap<String, MutableList<StatusBarNotification>>()

    fun add(sbn: StatusBarNotification) {
        val versions = synchronized(waiting) {
            waiting[sbn.key]?.let {
                it += sbn
                return
            }
            mutableListOf(sbn).also { waiting[sbn.key] = it }
        }
        scope.launch {
            delay(DELAY)
            synchronized(waiting) { waiting.remove(sbn.key, versions) }
            try {
                receive(versions)
            } catch (e: CancellationException) {
                throw e
            } catch (_: RuntimeException) {
                // A failed read or database write must never expose bank data in logs.
            }
        }
    }

    /** Call it when the jobs of [scope] are cancelled. Otherwise new versions would join a list that nobody imports. */
    fun clear() = synchronized(waiting) { waiting.clear() }

    companion object {
        val DELAY = 10.seconds
    }
}
