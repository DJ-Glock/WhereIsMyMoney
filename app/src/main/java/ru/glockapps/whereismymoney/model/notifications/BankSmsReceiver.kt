package ru.glockapps.whereismymoney.model.notifications

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Telephony
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Reads bank messages directly, because Android can hide their text from notification listeners. */
class BankSmsReceiver : BroadcastReceiver() {
    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Dependencies {
        fun importer(): BankNotificationImporter
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        // One broadcast contains all parts of a single long message.
        val parts = Telephony.Sms.Intents.getMessagesFromIntent(intent)?.filterNotNull().orEmpty()
        val first = parts.firstOrNull() ?: return
        val body = parts.joinToString("") { it.displayMessageBody.orEmpty() }
        val importer = EntryPointAccessors.fromApplication(context, Dependencies::class.java).importer()
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                importer.receiveSms(first.displayOriginatingAddress.orEmpty(), body, first.timestampMillis)
            } catch (_: RuntimeException) {
                // A failed database write must never expose bank data in logs.
            } finally {
                pending.finish()
            }
        }
    }
}

internal fun Context.hasSmsAccess(): Boolean = checkSelfPermission(Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED
