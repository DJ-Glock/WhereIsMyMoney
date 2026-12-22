package ru.glockapps.whereismymoney.model.services.modules

import android.content.ComponentName
import android.content.Context
import android.service.notification.NotificationListenerService
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import ru.glockapps.whereismymoney.model.notifications.BankNotificationImporter
import ru.glockapps.whereismymoney.model.notifications.BankNotificationScanner
import ru.glockapps.whereismymoney.model.notifications.BankNotificationListener
import ru.glockapps.whereismymoney.model.notifications.NotificationScan
import ru.glockapps.whereismymoney.model.notifications.hasNotificationAccess

@Module
@InstallIn(SingletonComponent::class)
object NotificationScannerModule {
    @Provides
    @IntoSet
    fun notificationScanner(
        @ApplicationContext context: Context,
        importer: BankNotificationImporter,
    ): BankNotificationScanner = BankNotificationScanner {
        val component = ComponentName(context, BankNotificationListener::class.java)
        if (!context.hasNotificationAccess(component)) return@BankNotificationScanner NotificationScan.Paused
        importer.scan { NotificationListenerService.requestRebind(component) }
    }
}
