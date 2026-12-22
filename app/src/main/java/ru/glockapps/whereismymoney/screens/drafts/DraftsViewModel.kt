package ru.glockapps.whereismymoney.screens.drafts

import androidx.annotation.StringRes
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import ru.glockapps.whereismymoney.main.WhereIsMyMoneyViewModel
import ru.glockapps.whereismymoney.model.database.AppDatabase
import ru.glockapps.whereismymoney.model.database.entities.Account
import ru.glockapps.whereismymoney.model.database.entities.BankNotification
import ru.glockapps.whereismymoney.model.database.entities.Category
import ru.glockapps.whereismymoney.model.database.entities.NotificationImportSettings
import ru.glockapps.whereismymoney.model.database.entities.expenseSelection
import ru.glockapps.whereismymoney.model.database.entities.sortedAccounts
import ru.glockapps.whereismymoney.model.enums.transaction.TransactionType
import ru.glockapps.whereismymoney.model.notifications.BankNotificationScanner
import ru.glockapps.whereismymoney.model.notifications.NotificationScan
import ru.glockapps.whereismymoney.model.notifications.scanActiveNotifications
import javax.inject.Inject
import ru.glockapps.whereismymoney.R.string as AppText

data class DraftsState(
    val pending: List<BankNotification> = emptyList(),
    val accounts: Map<Int, Account> = emptyMap(),
    val scan: NotificationScan? = null,
    val settings: NotificationImportSettings = NotificationImportSettings(enabled = false),
    val hasActiveChannel: Boolean = false,
    val categories: Map<Int, Category> = emptyMap(),
) {
    fun categoryFor(notification: BankNotification): String? {
        val draft = notification.draft ?: return null
        return categories.expenseSelection(draft.suggestedCategoryId, draft.suggestedSubcategoryId)?.label
    }

    fun accountFor(notification: BankNotification): Account? {
        val draft = notification.draft ?: return null
        if (draft.type == TransactionType.TRANSFER) {
            val target = accounts[draft.targetAccountId] ?: return null
            if (target.id == draft.accountId || target.currency != draft.targetCurrency) return null
        }
        return accounts[draft.accountId]?.takeIf { it.currency == draft.currency }
    }

    /** Why refresh has nothing to read. SMS arrive without it, but only with the permission and an active channel. */
    @StringRes
    fun pausedHint(smsAccess: Boolean): Int = when {
        settings.enabled || !settings.smsEnabled -> AppText.drafts_paused
        !smsAccess -> AppText.sms_access_needed
        !hasActiveChannel -> AppText.sms_no_channel
        else -> AppText.drafts_sms_only
    }
}

@HiltViewModel
class DraftsViewModel @Inject constructor(database: AppDatabase, private val scanners: Set<@JvmSuppressWildcards BankNotificationScanner>) :
    WhereIsMyMoneyViewModel(database) {
    private val dao = database.bankNotificationDao()
    private val scan = MutableStateFlow<NotificationScan?>(null)

    val state = combine(
        dao.pending(),
        database.accountDao().selectActiveAccountsWithGroups(),
        database.categoryDao().selectAllCategories(),
        scan,
        combine(dao.observeImport(), dao.observeChannels(), ::Pair),
    ) { pending, groups, categories, result, (settings, channels) ->
        val accounts = groups.sortedAccounts().associateBy { it.id }
        DraftsState(
            pending = pending,
            accounts = accounts,
            categories = categories.associateBy { it.id },
            scan = result,
            settings = settings ?: NotificationImportSettings(enabled = false),
            hasActiveChannel = channels.any { it.hasActiveAccounts(accounts.keys) },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DraftsState())

    fun refresh() = launchOnce(NotificationScan.Reading) {
        scan.value = NotificationScan.Reading
        scan.value = scanners.scanActiveNotifications()
    }

    fun dismiss(id: String) {
        launchCatching { dao.finish(id) }
    }
}
