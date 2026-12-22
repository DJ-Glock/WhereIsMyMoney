package ru.glockapps.whereismymoney.screens.drafts

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import ru.glockapps.whereismymoney.common.composable.BasicButton
import ru.glockapps.whereismymoney.common.composable.BasicTextButton
import ru.glockapps.whereismymoney.common.composable.BasicToolbar
import ru.glockapps.whereismymoney.common.composable.dateLocale
import ru.glockapps.whereismymoney.common.composable.formatShortDate
import ru.glockapps.whereismymoney.common.models.currency.PriceFormatter
import ru.glockapps.whereismymoney.common.models.date.DateConverter.formatShortTime
import ru.glockapps.whereismymoney.common.theme.Typography
import ru.glockapps.whereismymoney.common.theme.WhereIsMyMoneyTheme
import ru.glockapps.whereismymoney.model.database.entities.Account
import ru.glockapps.whereismymoney.model.database.entities.BankDraft
import ru.glockapps.whereismymoney.model.database.entities.BankNotification
import ru.glockapps.whereismymoney.model.enums.transaction.TransactionType
import ru.glockapps.whereismymoney.model.notifications.NotificationScan
import ru.glockapps.whereismymoney.model.notifications.hasSmsAccess
import java.math.BigDecimal
import java.time.LocalDateTime
import java.util.Currency
import ru.glockapps.whereismymoney.R.drawable as AppIcon
import ru.glockapps.whereismymoney.R.string as AppText

@Composable
fun DraftsScreen(onReview: (String) -> Unit, viewModel: DraftsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    var smsAccess by remember { mutableStateOf(false) }
    LifecycleResumeEffect(context) {
        smsAccess = context.hasSmsAccess()
        onPauseOrDispose { }
    }
    DraftsContent(state, state.pausedHint(smsAccess), viewModel::refresh, onReview, viewModel::dismiss)
}

@Composable
private fun DraftsContent(
    state: DraftsState,
    @StringRes pausedHint: Int,
    onRefresh: () -> Unit,
    onReview: (String) -> Unit,
    onDismiss: (String) -> Unit,
) {
    var dismissId by rememberSaveable { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxSize()) {
        BasicToolbar(title = AppText.drafts) {
            IconButton(onClick = onRefresh, enabled = state.scan != NotificationScan.Reading) {
                Icon(
                    painter = painterResource(AppIcon.ic_btn_refresh),
                    contentDescription = stringResource(AppText.drafts_scan),
                    modifier = Modifier.size(26.dp),
                )
            }
        }
        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (state.pending.isEmpty()) {
                item { Text(stringResource(AppText.drafts_empty), color = colorScheme.onSurfaceVariant) }
            }
            items(state.pending, key = { it.id }) { notification ->
                DraftCard(
                    notification = notification,
                    account = state.accountFor(notification),
                    targetAccount = notification.draft?.targetAccountId?.let(state.accounts::get),
                    category = state.categoryFor(notification),
                    onReview = { onReview(notification.id) },
                    onDismiss = { dismissId = notification.id },
                )
            }
        }
        DraftSummary(state.pending.size, state.scan, pausedHint, onRefresh)
    }

    state.pending.firstOrNull { it.id == dismissId }?.let { notification ->
        AlertDialog(
            onDismissRequest = { dismissId = null },
            title = { Text(stringResource(AppText.draft_dismiss_prompt)) },
            text = { Text(notification.draft?.merchant.orEmpty()) },
            confirmButton = {
                BasicTextButton(AppText.draft_dismiss) {
                    onDismiss(notification.id)
                    dismissId = null
                }
            },
            dismissButton = { BasicTextButton(AppText.cancel) { dismissId = null } },
        )
    }
}

@Composable
private fun DraftSummary(pendingCount: Int, scan: NotificationScan?, @StringRes pausedHint: Int, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 12.dp)) {
        Column(
            modifier = Modifier.padding(12.dp).semantics { liveRegion = LiveRegionMode.Polite },
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(stringResource(AppText.drafts_pending, pendingCount), style = Typography.titleMedium)
            val message = when (scan) {
                null -> AppText.drafts_hint
                NotificationScan.Reading -> AppText.drafts_scanning
                NotificationScan.Paused -> pausedHint
                NotificationScan.Disconnected -> AppText.drafts_disconnected
                NotificationScan.Failed -> AppText.drafts_scan_failed
                is NotificationScan.Result -> null
            }
            if (message != null) Text(stringResource(message), style = Typography.bodyMedium)
            if (scan is NotificationScan.Result) {
                Text(
                    stringResource(AppText.drafts_scan_result, scan.total, scan.added),
                    style = Typography.bodyMedium,
                )
                if (scan.total > 0) {
                    Text(
                        stringResource(AppText.drafts_scan_details, scan.duplicates, scan.unrecognized, scan.errors),
                        style = Typography.bodySmall,
                        color = colorScheme.onSurfaceVariant,
                    )
                }
                if (scan.partial) Text(stringResource(AppText.drafts_partial), color = colorScheme.error)
            }
        }
    }
}

@Composable
private fun DraftCard(
    notification: BankNotification,
    account: Account?,
    targetAccount: Account?,
    category: String?,
    onReview: () -> Unit,
    onDismiss: () -> Unit,
) {
    val draft = notification.draft ?: return
    val type = stringResource(
        when (draft.type) {
            TransactionType.INCOME -> AppText.INCOME
            TransactionType.REFUND -> AppText.REFUND
            TransactionType.TRANSFER -> AppText.TRANSFER
            else -> AppText.EXPENSE
        },
    )
    val locale = dateLocale()
    val amount = PriceFormatter.formatPrice(draft.amount, draft.currency.getSymbol(locale), locale)
    val date = formatShortDate(notification.postedAt)
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (draft.merchant.isNotBlank()) Text(draft.merchant, style = Typography.titleMedium)
            Text("$type · $amount", style = Typography.bodyLarge)
            Text("$date · ${formatShortTime(notification.postedAt, locale)}", style = Typography.bodySmall)
            val accounts = when {
                account == null -> stringResource(AppText.draft_unavailable)
                targetAccount != null -> "${account.name} → ${targetAccount.name} · ${targetAccount.currency.currencyCode}"
                else -> account.name
            }
            Text(accounts, style = Typography.bodyMedium)
            if (category != null) Text(category, style = Typography.bodyMedium, color = colorScheme.primary)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BasicTextButton(AppText.draft_dismiss, Modifier.weight(1f), action = onDismiss)
                BasicButton(AppText.draft_review, Modifier.weight(1f), enabled = account != null, action = onReview)
            }
        }
    }
}

@Preview(locale = "ru", widthDp = 360, heightDp = 800, showBackground = true)
@Composable
private fun DraftsPreview() {
    val account = Account(id = 1, name = "Main", currency = Currency.getInstance("EUR"))
    val notification = BankNotification(
        "preview",
        "sample",
        LocalDateTime.of(2026, 12, 22, 14, 30),
        BankDraft(account.id, TransactionType.EXPENSE, BigDecimal("30.48"), account.currency, "LEDO"),
    )
    val target = Account(id = 2, name = "Savings", currency = Currency.getInstance("USD"))
    val transfer = notification.copy(
        id = "transfer",
        draft = BankDraft(
            account.id, TransactionType.TRANSFER, BigDecimal("25"), account.currency, "",
            targetAccountId = target.id, targetCurrency = target.currency,
        ),
    )
    WhereIsMyMoneyTheme {
        DraftsContent(
            state = DraftsState(
                pending = listOf(notification, transfer),
                accounts = mapOf(account.id to account, target.id to target),
                scan = NotificationScan.Result(added = 2, duplicates = 1, unrecognized = 1),
            ),
            pausedHint = AppText.drafts_paused,
            onRefresh = {},
            onReview = {},
            onDismiss = {},
        )
    }
}
