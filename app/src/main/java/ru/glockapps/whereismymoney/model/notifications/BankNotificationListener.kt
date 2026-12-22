package ru.glockapps.whereismymoney.model.notifications

import android.app.Notification
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.os.Process
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

// Keep the component name so existing Android notification access grants stay valid.
@AndroidEntryPoint
class BankNotificationListener : NotificationListenerService() {
    @Inject
    lateinit var importer: BankNotificationImporter

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val reader: NotificationReader = {
        withContext(Dispatchers.IO) {
            activeNotifications?.filter { it.isImportCandidate() }
        }
    }
    private val queue = NotificationQueue(scope) { importer.receive(*it.toTypedArray()) }

    override fun onListenerConnected() {
        super.onListenerConnected()
        importer.connect(reader)
        scope.launch {
            try {
                // Some notifications could come while the service was off.
                reader()?.forEach(queue::add)
            } catch (e: CancellationException) {
                throw e
            } catch (_: RuntimeException) {
                // The list is not available. Refresh in Drafts reads it again.
            }
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.isImportCandidate()) queue.add(sbn)
    }

    override fun onListenerDisconnected() {
        importer.disconnect(reader)
        scope.coroutineContext.cancelChildren()
        queue.clear()
        super.onListenerDisconnected()
    }

    override fun onDestroy() {
        importer.disconnect(reader)
        scope.cancel()
        super.onDestroy()
    }
}

internal fun Context.hasNotificationAccess(component: ComponentName): Boolean = try {
    getSystemService(NotificationManager::class.java)?.isNotificationListenerAccessGranted(component) == true
} catch (_: SecurityException) {
    false
}

internal fun StatusBarNotification.isImportCandidate(): Boolean = user == Process.myUserHandle() &&
    (notification.flags and Notification.FLAG_GROUP_SUMMARY) == 0
