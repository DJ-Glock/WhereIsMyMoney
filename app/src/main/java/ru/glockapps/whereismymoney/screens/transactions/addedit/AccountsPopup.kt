package ru.glockapps.whereismymoney.screens.transactions.addedit

import android.annotation.SuppressLint
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import ru.glockapps.whereismymoney.common.composable.BasicButton
import ru.glockapps.whereismymoney.common.ext.isNegative
import ru.glockapps.whereismymoney.common.ext.isPositive
import ru.glockapps.whereismymoney.common.models.currency.PriceFormatter
import ru.glockapps.whereismymoney.common.theme.DarkGreen
import ru.glockapps.whereismymoney.common.theme.Typography
import ru.glockapps.whereismymoney.common.theme.WhereIsMyMoneyTheme
import ru.glockapps.whereismymoney.main.getResourceId
import ru.glockapps.whereismymoney.model.database.entities.Account
import ru.glockapps.whereismymoney.model.database.entities.AccountGroup
import ru.glockapps.whereismymoney.model.database.entities.FxRate
import ru.glockapps.whereismymoney.model.database.entities.Settings
import ru.glockapps.whereismymoney.model.database.entities.sumUpBalance
import ru.glockapps.whereismymoney.model.defaults.AccountIcons.DEFAULT_ACCOUNT_ICON_NAME
import ru.glockapps.whereismymoney.model.enums.account.AccountType
import java.math.BigDecimal
import java.time.LocalDateTime
import java.util.Currency
import ru.glockapps.whereismymoney.R.string as AppText

/** Duration of the animation that opens the popup */
private const val ACCOUNTS_POPUP_ANIMATION_MS = 300

@SuppressLint("UnusedMaterial3ScaffoldPaddingParameter")
@Composable
fun AccountsPopup(
    onDismiss: () -> Unit,
    accounts: Map<AccountGroup, List<Account>> = emptyMap(),
    accountToSkip: Account? = null,
    settings: Settings = Settings(),
    fxRates: List<FxRate> = emptyList(),
    onAccountSelect: (Int) -> Unit
) {
    // 0 = hidden below its position, 1 = fully shown
    val openProgress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        openProgress.animateTo(1f, tween(ACCOUNTS_POPUP_ANIMATION_MS))
    }

    Popup(alignment = Alignment.BottomStart, onDismissRequest = { onDismiss() }) {
        BackHandler { onDismiss() }

        Column(
            modifier = Modifier
                .graphicsLayer {
                    alpha = openProgress.value
                    translationY = (1f - openProgress.value) * size.height
                }
                .background(colorScheme.background),
            verticalArrangement = Arrangement.Top,
        ) {
            HorizontalDivider(color = colorScheme.primary)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val groups = accounts.keys.toList().sortedBy { it.position }
                    groups.forEach { group ->
                        val accounts = accounts[group] ?: emptyList()
                        val balance = accounts.sumUpBalance(settings.defaultCurrency, fxRates)
                        val balanceText = PriceFormatter.formatPrice(balance, settings.defaultCurrency.symbol)
                        val textColor = if (balance.isNegative()) Color.Red else colorScheme.primary

                        Card(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.padding(8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.fillMaxWidth(0.7F)) {
                                    Text(
                                        text = group.name,
                                        style = Typography.titleMedium,
                                    )
                                }
                                Column {
                                    Text(
                                        modifier = Modifier.fillMaxWidth(),
                                        text = balanceText,
                                        color = textColor,
                                        textAlign = TextAlign.Right,
                                        style = Typography.titleMedium,
                                    )
                                }
                            }

                            accounts.filterNot { it == accountToSkip }.forEach { account ->
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(4.dp)
                                        .clickable(
                                            onClick = {
                                                onAccountSelect(account.id)
                                            },
                                        ),
                                    colors = CardDefaults.elevatedCardColors(),
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth(0.15f),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center,
                                        ) {
                                            val iconName = account.iconName.ifEmpty { DEFAULT_ACCOUNT_ICON_NAME }
                                            val tintColor = when (account.colorLong.compareTo(0) == 0) {
                                                true -> LocalContentColor.current
                                                false -> account.color
                                            }

                                            Box(
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .clip(CircleShape)
                                                    .background(tintColor),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Image(
                                                    painter = painterResource(getResourceId(iconName)),
                                                    contentDescription = "",
                                                    modifier = Modifier.size(40.dp),
                                                )
                                            }
                                        }
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth(0.7f)
                                                .padding(8.dp),
                                        ) {
                                            Row(Modifier.fillMaxWidth()) {
                                                Text(
                                                    text = account.name,
                                                    style = Typography.titleMedium,
                                                )
                                            }
                                            Row(Modifier.fillMaxWidth()) {
                                                val text = stringResource(account.type.resourceId)
                                                Text(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    text = text,
                                                    style = Typography.bodyLarge,
                                                )
                                            }
                                        }

                                        Column(
                                            Modifier
                                                .fillMaxWidth()
                                                .padding(end = 8.dp),
                                        ) {
                                            val symbol = account.currency.symbol

                                            Row(Modifier.fillMaxWidth()) {
                                                val accBalanceText = PriceFormatter.formatPrice(account.balance, symbol)
                                                val balanceTextColor =
                                                    if (account.balance.isNegative()) Color.Red else colorScheme.primary

                                                Text(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    text = accBalanceText,
                                                    color = balanceTextColor,
                                                    style = Typography.titleMedium,
                                                    textAlign = TextAlign.Right,
                                                )
                                            }
                                            if (account.type == AccountType.CREDIT) {
                                                val creditLeft = account.creditLeft
                                                val creditLeftText = PriceFormatter.formatPrice(creditLeft, symbol)
                                                val creditColor = if (creditLeft.isPositive()) DarkGreen else colorScheme.primary

                                                Row(Modifier.fillMaxWidth()) {
                                                    Text(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        text = creditLeftText,
                                                        color = creditColor,
                                                        style = Typography.bodyLarge,
                                                        textAlign = TextAlign.Right,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    BasicButton(
                        text = AppText.cancel, modifier = Modifier
                            .fillMaxWidth()
                            .padding(8.dp)
                    ) {
                        onDismiss()
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun AccountsPopupPreview() {
    WhereIsMyMoneyTheme {
        AccountsPopup(
            accounts = mapOf(
                AccountGroup() to listOf(
                    Account(
                        0, "Wallet", Currency.getInstance("EUR"), AccountType.CURRENT, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                        LocalDateTime.now(), null, false, 0, 1, "", 0,
                    ),
                ),
                AccountGroup(1, "N26", 2, true) to listOf(
                    Account(
                        1, "N26 Main", Currency.getInstance("EUR"), AccountType.CURRENT, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                        LocalDateTime.now(), null, false, 1, 2, "", 0,
                    ),
                    Account(
                        2, "N26 Payments", Currency.getInstance("EUR"), AccountType.CURRENT, BigDecimal.ZERO, BigDecimal("2500"), BigDecimal.ZERO,
                        LocalDateTime.now(), null, false, 1, 3, "", 0,
                    ),
                ),
                AccountGroup(2, "DB", 3, false) to listOf(
                    Account(
                        2, "DB MC", Currency.getInstance("EUR"), AccountType.CREDIT, BigDecimal.ZERO, BigDecimal("100"), BigDecimal("2500"),
                        LocalDateTime.now(), null, false, 2, 4, "", 0,
                    ),
                ),
            ),
            accountToSkip = Account(
                1, "N26 Main", Currency.getInstance("EUR"), AccountType.CURRENT, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                LocalDateTime.now(), null, false, 1, 2, "", 0,
            ),
            onDismiss = {},
            onAccountSelect = { 1 }
        )
    }
}
