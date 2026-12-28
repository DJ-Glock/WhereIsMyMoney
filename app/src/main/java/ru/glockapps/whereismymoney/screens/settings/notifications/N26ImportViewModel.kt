package ru.glockapps.whereismymoney.screens.settings.notifications

import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import ru.glockapps.whereismymoney.common.snackbar.SnackbarManager
import ru.glockapps.whereismymoney.main.WhereIsMyMoneyViewModel
import ru.glockapps.whereismymoney.model.database.AppDatabase
import ru.glockapps.whereismymoney.model.database.entities.Account
import ru.glockapps.whereismymoney.model.database.entities.BankChannel
import ru.glockapps.whereismymoney.model.database.entities.sortedAccounts
import ru.glockapps.whereismymoney.model.notifications.ManualDraftResult
import ru.glockapps.whereismymoney.model.notifications.createManualDraft
import javax.inject.Inject
import ru.glockapps.whereismymoney.R.string as AppText

data class NotificationImportState(
    val accounts: List<Account> = emptyList(),
    val channels: List<BankChannel> = emptyList(),
    val enabled: Boolean = false,
    val smsEnabled: Boolean = false,
    val editing: BankChannel? = null,
    val message: String = "",
) {
    val activeAccountIds: Set<Int> = accounts.mapTo(mutableSetOf()) { it.id }
    val hasActiveChannel: Boolean get() = channels.any { it.hasActiveAccounts(activeAccountIds) }
}

sealed interface NotificationImportEvent {
    data class Edit(val channel: BankChannel?) : NotificationImportEvent
    data class Save(val channel: BankChannel) : NotificationImportEvent
    data class Delete(val id: Int) : NotificationImportEvent
    data class Move(val id: Int, val up: Boolean) : NotificationImportEvent
    data class SetEnabled(val enabled: Boolean) : NotificationImportEvent
    data class SetSmsEnabled(val enabled: Boolean) : NotificationImportEvent
    class SetMessage(val text: String) : NotificationImportEvent
    data object CreateDraft : NotificationImportEvent
}

@HiltViewModel
class NotificationImportViewModel @Inject constructor(private val database: AppDatabase) : WhereIsMyMoneyViewModel(database) {
    private val dao = database.bankNotificationDao()
    private val settingsDao = database.settingsDao()
    private val editing = MutableStateFlow<BankChannel?>(null)
    private val message = MutableStateFlow("")

    val state = combine(
        database.accountDao().selectActiveAccountsWithGroups(),
        dao.observeChannels(),
        settingsDao.selectSettings(),
        editing,
        message,
    ) { groups, channels, settings, editor, text ->
        NotificationImportState(
            accounts = groups.sortedAccounts(),
            channels = channels,
            enabled = settings.importNotifications,
            smsEnabled = settings.importSms,
            editing = editor,
            message = text,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), NotificationImportState())

    fun onEvent(event: NotificationImportEvent) {
        when (event) {
            is NotificationImportEvent.Edit -> editing.value = event.channel

            is NotificationImportEvent.Move -> launchCatching { dao.moveChannel(event.id, event.up) }

            is NotificationImportEvent.Delete -> launchOnce(event) {
                dao.deleteChannel(event.id)
                if (editing.value?.id == event.id) editing.value = null
            }

            is NotificationImportEvent.Save -> launchOnce(event) {
                if (dao.saveChannel(event.channel)) {
                    if (editing.value?.id == event.channel.id) editing.value = null
                } else {
                    SnackbarManager.showMessage(AppText.channel_save_failed)
                }
            }

            is NotificationImportEvent.SetEnabled -> {
                if (event.enabled && !state.value.hasActiveChannel) return
                launchCatching { settingsDao.updateImportNotifications(event.enabled) }
            }

            is NotificationImportEvent.SetSmsEnabled -> {
                if (event.enabled && !state.value.hasActiveChannel) return
                launchCatching { settingsDao.updateImportSms(event.enabled) }
            }

            is NotificationImportEvent.SetMessage -> message.value = event.text

            NotificationImportEvent.CreateDraft -> launchOnce(event) {
                val text = message.value
                if (text.isBlank()) return@launchOnce
                val result = when (database.createManualDraft(text)) {
                    ManualDraftResult.CREATED -> {
                        message.compareAndSet(text, "")
                        AppText.manual_draft_created
                    }

                    ManualDraftResult.NO_MATCH -> AppText.manual_draft_no_match

                    ManualDraftResult.MULTIPLE -> AppText.manual_draft_multiple
                }
                SnackbarManager.showMessage(result)
            }
        }
    }
}
