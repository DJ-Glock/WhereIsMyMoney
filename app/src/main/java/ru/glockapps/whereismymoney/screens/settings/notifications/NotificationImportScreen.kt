package ru.glockapps.whereismymoney.screens.settings.notifications

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import ru.glockapps.whereismymoney.common.composable.BasicTextButton
import ru.glockapps.whereismymoney.common.composable.BasicToolbar
import ru.glockapps.whereismymoney.common.composable.DropdownSelector
import ru.glockapps.whereismymoney.common.composable.RemoveConfirmationDialog
import ru.glockapps.whereismymoney.common.models.impl.GenericDropdownListItem
import ru.glockapps.whereismymoney.common.snackbar.SnackbarManager
import ru.glockapps.whereismymoney.common.theme.Typography
import ru.glockapps.whereismymoney.common.theme.WhereIsMyMoneyTheme
import ru.glockapps.whereismymoney.model.database.entities.Account
import ru.glockapps.whereismymoney.model.database.entities.BankChannel
import ru.glockapps.whereismymoney.model.enums.transaction.DecimalSeparator
import ru.glockapps.whereismymoney.model.enums.transaction.TransactionType
import ru.glockapps.whereismymoney.model.notifications.BankNotificationListener
import ru.glockapps.whereismymoney.model.notifications.BankNotificationParser
import ru.glockapps.whereismymoney.model.notifications.hasNotificationAccess
import ru.glockapps.whereismymoney.model.notifications.hasSmsAccess
import ru.glockapps.whereismymoney.R.drawable as AppIcon
import ru.glockapps.whereismymoney.R.string as AppText

@Composable
fun NotificationImportScreen(
    viewModel: NotificationImportViewModel = hiltViewModel(),
    rulesViewModel: NotificationRulesViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val component = remember(context) { ComponentName(context, BankNotificationListener::class.java) }
    val state by viewModel.state.collectAsState()
    val rules by rulesViewModel.state.collectAsState()
    var access by remember { mutableStateOf(false) }
    var smsAccess by remember { mutableStateOf(false) }
    val smsRequest = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        smsAccess = granted
        if (granted) viewModel.onEvent(NotificationImportEvent.SetSmsEnabled(true)) else SnackbarManager.showMessage(AppText.sms_access_needed)
    }
    LifecycleResumeEffect(component) {
        access = context.hasNotificationAccess(component)
        smsAccess = context.hasSmsAccess()
        onPauseOrDispose { }
    }
    NotificationImportContent(
        state = state,
        access = access,
        onManageAccess = { context.openAccessSettings(component) },
        sms = SmsAccess(
            available = remember(context) { context.packageManager.hasSystemFeature(PackageManager.FEATURE_TELEPHONY) },
            granted = smsAccess,
            onRequest = { smsRequest.launch(Manifest.permission.RECEIVE_SMS) },
            onOpenSettings = { context.openAppSettings() },
        ),
        onEvent = viewModel::onEvent,
        rules = rules,
        onRuleEvent = rulesViewModel::onEvent,
    )
}

private class SmsAccess(val available: Boolean, val granted: Boolean, val onRequest: () -> Unit, val onOpenSettings: () -> Unit)

private fun Context.openAppSettings() {
    try {
        startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))
    } catch (_: ActivityNotFoundException) {
        SnackbarManager.showMessage(AppText.sms_access_needed)
    }
}

private fun Context.openAccessSettings(component: ComponentName) {
    val details = Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
        .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, component.flattenToString())
    for (intent in listOf(details, Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))) {
        try {
            startActivity(intent)
            return
        } catch (_: ActivityNotFoundException) {
            // Some devices only expose the list of listeners.
        } catch (_: SecurityException) {
            // The device may restrict this settings page.
        }
    }
    SnackbarManager.showMessage(AppText.notification_access_needed)
}

@Composable
private fun NotificationImportContent(
    state: NotificationImportState,
    access: Boolean,
    onManageAccess: () -> Unit,
    sms: SmsAccess,
    onEvent: (NotificationImportEvent) -> Unit,
    rules: NotificationRulesState,
    onRuleEvent: (NotificationRuleEvent) -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        BasicToolbar(title = AppText.bank_notifications)
        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f).imePadding(),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { ImportAccess(state, access, onManageAccess, onEvent) }
            if (sms.available) item { SmsImport(state, sms, onEvent) }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(AppText.notification_channels), style = Typography.titleMedium)
                    Text(stringResource(AppText.channel_hint), style = Typography.bodySmall)
                    if (state.accounts.isEmpty()) Text(stringResource(AppText.channel_no_accounts))
                    BasicTextButton(AppText.channel_add, Modifier.fillMaxWidth(), enabled = state.accounts.isNotEmpty()) {
                        onEvent(NotificationImportEvent.Edit(BankChannel()))
                    }
                }
            }
            itemsIndexed(state.channels, key = { _, channel -> "channel-${channel.id}" }) { index, channel ->
                val account = state.accounts.firstOrNull { it.id == channel.accountId }
                val target = state.accounts.firstOrNull { it.id == channel.targetAccountId }
                Card(Modifier.fillMaxWidth().animateItem()) {
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .clickable(onClickLabel = stringResource(AppText.channel_edit)) {
                                onEvent(NotificationImportEvent.Edit(channel))
                            }.padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("${index + 1}. ${channel.name}", style = Typography.titleMedium)
                            if (account == null || !channel.hasActiveAccounts(state.activeAccountIds)) {
                                Text(stringResource(AppText.channel_unavailable), color = colorScheme.error)
                            } else {
                                val type = stringResource(channel.type.label())
                                val from = "${account.name} · ${account.currency.currencyCode}"
                                val to = target?.let { " → ${it.name} · ${it.currency.currencyCode}" }.orEmpty()
                                Text("$type · $from$to", style = Typography.bodyMedium)
                            }
                            Text(channel.pattern, style = Typography.bodySmall, color = colorScheme.onSurfaceVariant)
                        }
                        IconButton(
                            enabled = index > 0,
                            onClick = { onEvent(NotificationImportEvent.Move(channel.id, up = true)) },
                        ) {
                            Icon(painterResource(AppIcon.ic_btn_up), stringResource(AppText.rule_up), Modifier.size(20.dp))
                        }
                        IconButton(
                            enabled = index < state.channels.lastIndex,
                            onClick = { onEvent(NotificationImportEvent.Move(channel.id, up = false)) },
                        ) {
                            Icon(painterResource(AppIcon.ic_btn_down), stringResource(AppText.rule_down), Modifier.size(20.dp))
                        }
                    }
                }
            }
            notificationRules(rules, onRuleEvent)
            item(key = "message-check") { MessageCheck(state.message, onEvent) }
        }
    }
    ChannelDialog(state, onEvent)
    NotificationRuleDialog(rules, onRuleEvent)
}

@Composable
private fun MessageCheck(message: String, onEvent: (NotificationImportEvent) -> Unit) {
    val focusManager = LocalFocusManager.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(AppText.manual_message_check), style = Typography.titleMedium)
        OutlinedTextField(
            value = message,
            onValueChange = { onEvent(NotificationImportEvent.SetMessage(it)) },
            label = { Text(stringResource(AppText.manual_message_text)) },
            minLines = 3,
            maxLines = 6,
            modifier = Modifier.fillMaxWidth(),
        )
        BasicTextButton(AppText.manual_draft_create, Modifier.fillMaxWidth(), enabled = message.isNotBlank()) {
            focusManager.clearFocus()
            onEvent(NotificationImportEvent.CreateDraft)
        }
    }
}

private fun TransactionType.label() = when (this) {
    TransactionType.INCOME -> AppText.INCOME
    TransactionType.REFUND -> AppText.REFUND
    TransactionType.TRANSFER -> AppText.TRANSFER
    else -> AppText.EXPENSE
}

private fun DecimalSeparator.label() = when (this) {
    DecimalSeparator.AUTO -> AppText.channel_separator_auto
    DecimalSeparator.DOT -> AppText.channel_separator_dot
    DecimalSeparator.COMMA -> AppText.channel_separator_comma
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChannelDialog(state: NotificationImportState, onEvent: (NotificationImportEvent) -> Unit) {
    val channel = state.editing ?: return
    var name by rememberSaveable(channel.id) { mutableStateOf(channel.name) }
    var type by rememberSaveable(channel.id) { mutableStateOf(channel.type) }
    var pattern by rememberSaveable(channel.id) { mutableStateOf(channel.pattern) }
    var accountId by rememberSaveable(channel.id) { mutableStateOf(channel.accountId) }
    var targetAccountId by rememberSaveable(channel.id) { mutableStateOf(channel.targetAccountId) }
    var separator by rememberSaveable(channel.id) { mutableStateOf(channel.decimalSeparator) }
    var deleting by rememberSaveable(channel.id) { mutableStateOf(false) }
    val close = { onEvent(NotificationImportEvent.Edit(null)) }
    val duplicate = state.channels.any { it.id != channel.id && it.name.equals(name.trim(), ignoreCase = true) }
    val valid = BankNotificationParser.validPattern(pattern)
    val types = BankNotificationParser.types.map { GenericDropdownListItem(stringResource(it.label()), it) }
    val separators = DecimalSeparator.entries.map { GenericDropdownListItem(stringResource(it.label()), it) }
    val accounts = state.accounts.map { GenericDropdownListItem("${it.name} · ${it.currency.currencyCode}", it.id) }
    val transfer = type == TransactionType.TRANSFER
    val targets = accounts.filter { it.value != accountId }
    val edited = channel.copy(
        name = name,
        type = type,
        pattern = pattern,
        accountId = accountId,
        targetAccountId = targetAccountId.takeIf { transfer },
        decimalSeparator = separator,
    )
    val canSave = name.isNotBlank() && !duplicate && valid && edited.hasActiveAccounts(state.activeAccountIds)
    if (deleting) {
        RemoveConfirmationDialog(
            title = stringResource(AppText.channel_delete),
            description = channel.name,
            onDismissRequest = { deleting = false },
            onConfirmation = { onEvent(NotificationImportEvent.Delete(channel.id)) },
            timer = 0,
        )
        return
    }

    AlertDialog(
        onDismissRequest = close,
        title = { Text(stringResource(if (channel.id == 0) AppText.channel_add else AppText.channel_edit)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(AppText.channel_name)) },
                    singleLine = true,
                    isError = duplicate,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (duplicate) Text(stringResource(AppText.channel_duplicate), color = colorScheme.error)
                DropdownSelector(
                    label = AppText.accounts_add_account_type,
                    options = types,
                    selection = types.first { it.value == type },
                    modifier = Modifier.fillMaxWidth(),
                    onNewValue = {
                        type = it.value as TransactionType
                        if (type != TransactionType.TRANSFER) targetAccountId = null
                    },
                )
                OutlinedTextField(
                    value = pattern,
                    onValueChange = { pattern = it },
                    label = { Text(stringResource(AppText.channel_pattern)) },
                    isError = pattern.isNotEmpty() && !valid,
                    minLines = 2,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    stringResource(AppText.channel_hint),
                    style = Typography.bodySmall,
                    color = if (pattern.isNotEmpty() && !valid) colorScheme.error else colorScheme.onSurfaceVariant,
                )
                DropdownSelector(
                    label = AppText.channel_separator,
                    options = separators,
                    selection = separators.first { it.value == separator },
                    modifier = Modifier.fillMaxWidth(),
                    onNewValue = { separator = it.value as DecimalSeparator },
                )
                DropdownSelector(
                    label = if (transfer) AppText.channel_source_account else AppText.channel_account,
                    options = accounts,
                    selection = accounts.firstOrNull { it.value == accountId }
                        ?: GenericDropdownListItem(stringResource(AppText.select_account), 0),
                    enabled = accounts.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth(),
                    onNewValue = {
                        accountId = it.value as Int
                        if (targetAccountId == accountId) targetAccountId = null
                    },
                )
                if (transfer) {
                    DropdownSelector(
                        label = AppText.channel_target_account,
                        options = targets,
                        selection = targets.firstOrNull { it.value == targetAccountId }
                            ?: GenericDropdownListItem(stringResource(AppText.select_account), 0),
                        enabled = targets.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth(),
                        onNewValue = { targetAccountId = it.value as Int },
                    )
                    if (accounts.size < 2) {
                        Text(stringResource(AppText.channel_two_accounts), color = colorScheme.error)
                    }
                }
                if (channel.id != 0) {
                    TextButton(onClick = { deleting = true }) {
                        Text(stringResource(AppText.context_menu_remove), color = colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            BasicTextButton(AppText.save, enabled = canSave) {
                onEvent(NotificationImportEvent.Save(edited))
            }
        },
        dismissButton = { BasicTextButton(AppText.cancel, action = close) },
    )
}

@Composable
private fun ImportAccess(state: NotificationImportState, access: Boolean, onManageAccess: () -> Unit, onEvent: (NotificationImportEvent) -> Unit) {
    val enabled = state.enabled
    val canToggle = enabled || (access && state.hasActiveChannel)
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(AppText.notification_privacy), style = Typography.bodySmall)
            Text(
                stringResource(if (access) AppText.notification_access_granted else AppText.notification_access_needed),
                style = Typography.bodyMedium,
            )
            BasicTextButton(AppText.notification_manage_access, Modifier.fillMaxWidth(), action = onManageAccess)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .toggleable(
                        value = enabled,
                        enabled = canToggle,
                        role = Role.Switch,
                        onValueChange = { onEvent(NotificationImportEvent.SetEnabled(it)) },
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(stringResource(AppText.notification_enabled), Modifier.weight(1f), style = Typography.titleMedium)
                Switch(checked = enabled, enabled = canToggle, onCheckedChange = null)
            }
            if (enabled && (!access || !state.hasActiveChannel)) {
                Text(stringResource(AppText.drafts_paused), color = colorScheme.error, style = Typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun SmsImport(state: NotificationImportState, sms: SmsAccess, onEvent: (NotificationImportEvent) -> Unit) {
    val enabled = state.smsEnabled
    val canToggle = enabled || state.hasActiveChannel
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .toggleable(
                        value = enabled,
                        enabled = canToggle,
                        role = Role.Switch,
                        onValueChange = {
                            if (it && !sms.granted) sms.onRequest() else onEvent(NotificationImportEvent.SetSmsEnabled(it))
                        },
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(stringResource(AppText.sms_enabled), Modifier.weight(1f), style = Typography.titleMedium)
                Switch(checked = enabled, enabled = canToggle, onCheckedChange = null)
            }
            Text(stringResource(AppText.sms_hint), style = Typography.bodySmall)
            if (enabled && !state.hasActiveChannel) {
                Text(stringResource(AppText.sms_no_channel), color = colorScheme.error, style = Typography.bodyMedium)
            }
            if (enabled && !sms.granted) {
                Text(stringResource(AppText.sms_access_needed), color = colorScheme.error, style = Typography.bodyMedium)
            }
            if (!sms.granted) BasicTextButton(AppText.sms_open_settings, Modifier.fillMaxWidth(), action = sms.onOpenSettings)
        }
    }
}

@Preview(locale = "ru", widthDp = 360, heightDp = 800, showBackground = true)
@Composable
private fun TransferChannelPreview() {
    WhereIsMyMoneyTheme {
        ChannelDialog(
            state = NotificationImportState(
                accounts = listOf(Account(id = 1, name = "Main"), Account(id = 2, name = "Savings")),
                editing = BankChannel(
                    name = "Savings",
                    type = TransactionType.TRANSFER,
                    pattern = "Sent \$AMOUNT",
                    accountId = 1,
                    targetAccountId = 2,
                ),
            ),
            onEvent = {},
        )
    }
}

@Preview(locale = "ru", widthDp = 360, heightDp = 1240, showBackground = true)
@Composable
private fun NotificationImportPreview() {
    WhereIsMyMoneyTheme {
        NotificationImportContent(
            state = NotificationImportState(
                accounts = listOf(Account(id = 1, name = "Main"), Account(id = 2, name = "Savings")),
                channels = listOf(
                    BankChannel(1, "Card", pattern = "*3752 Payment \$AMOUNT .*", accountId = 1),
                    BankChannel(2, "Savings", TransactionType.TRANSFER, "Sent \$AMOUNT", 1, targetAccountId = 2),
                ),
                enabled = true,
                message = "*3752 Payment 35.55 EUR\nEDEKA 5517",
            ),
            access = true,
            onManageAccess = {},
            sms = SmsAccess(available = true, granted = true, onRequest = {}, onOpenSettings = {}),
            onEvent = {},
            rules = NotificationRulesState(),
            onRuleEvent = {},
        )
    }
}
