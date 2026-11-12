package ru.glockapps.whereismymoney.common.composable

import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.fromColorLong
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ru.glockapps.whereismymoney.common.theme.Gold
import ru.glockapps.whereismymoney.main.getResourceId
import ru.glockapps.whereismymoney.model.database.entities.Account
import ru.glockapps.whereismymoney.model.database.entities.Category
import ru.glockapps.whereismymoney.model.defaults.AccountIcons.DEFAULT_ACCOUNT_ICON_NAME
import ru.glockapps.whereismymoney.model.defaults.ExpenseIcons.DEFAULT_EXPENSE_ICON_NAME
import ru.glockapps.whereismymoney.model.defaults.IncomeIcons.DEFAULT_INCOME_ICON_NAME
import ru.glockapps.whereismymoney.model.enums.category.CategoryType
import ru.glockapps.whereismymoney.R.drawable as AppIcon
import ru.glockapps.whereismymoney.R.string as AppText

/**
 * Filter button in the toolbar with a dropdown to choose which categories and accounts are shown.
 * Selection is a draft until user presses Apply; dismissing the dropdown discards it.
 */
@Composable
fun FilterMenu(
    categories: List<Category>,
    selectedCategoryIds: Set<Int>,
    filterActive: Boolean,
    onApply: (categoryIds: Set<Int>, accountIds: Set<Int>) -> Unit,
    accounts: List<Account> = emptyList(),
    selectedAccountIds: Set<Int> = emptySet(),
) {
    var expanded by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf(emptySet<Int>()) }
    var accountsDraft by remember { mutableStateOf(emptySet<Int>()) }

    Box {
        IconButton(onClick = {
            draft = selectedCategoryIds
            accountsDraft = selectedAccountIds
            expanded = true
        }) {
            Icon(
                painter = painterResource(AppIcon.ic_btn_filter),
                contentDescription = "",
                modifier = Modifier.size(26.dp),
                tint = if (filterActive) Gold else colorScheme.primary,
            )
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.width(300.dp),
        ) {
            // Only the list scrolls, buttons always stay visible below it
            Column(
                modifier = Modifier
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                categories.forEach { category ->
                    val selected = category.id in draft
                    FilterMenuItem(category.name, category.iconNameOrDefault(), category.colorLong, selected) {
                        draft = if (selected) draft - category.id else draft + category.id
                    }
                }

                if (categories.isNotEmpty() && accounts.isNotEmpty()) {
                    HorizontalDivider()
                }
                accounts.forEach { account ->
                    val selected = account.id in accountsDraft
                    val iconName = account.iconName.ifEmpty { DEFAULT_ACCOUNT_ICON_NAME }
                    FilterMenuItem(account.name, iconName, account.colorLong, selected) {
                        accountsDraft = if (selected) accountsDraft - account.id else accountsDraft + account.id
                    }
                }
            }

            HorizontalDivider()

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                SelectAllButton(AppText.filter_all_accounts) { accountsDraft = accounts.map { it.id }.toSet() }
                SelectAllButton(AppText.filter_all_categories) { draft = categories.map { it.id }.toSet() }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                TextButton(onClick = {
                    draft = emptySet()
                    accountsDraft = emptySet()
                }) {
                    Text(stringResource(AppText.statistics_filter_clear))
                }
                TextButton(
                    // nothing to show with an empty selection
                    enabled = (categories.isEmpty() || draft.isNotEmpty()) &&
                        (accounts.isEmpty() || accountsDraft.isNotEmpty()),
                    onClick = {
                        onApply(draft, accountsDraft)
                        expanded = false
                    },
                ) {
                    Text(stringResource(AppText.statistics_filter_apply))
                }
            }
        }
    }
}

@Composable
private fun SelectAllButton(@StringRes text: Int, onClick: () -> Unit) {
    TextButton(onClick = onClick) {
        Text(stringResource(text))
    }
}

@Composable
private fun FilterMenuItem(name: String, iconName: String, colorLong: Long, selected: Boolean, onClick: () -> Unit) {
    DropdownMenuItem(
        text = {
            Text(
                text = name,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        leadingIcon = {
            // Colored circle like on the categories screen, so dark icons are visible in the dark theme
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(if (colorLong == 0L) colorScheme.primary else Color.fromColorLong(colorLong)),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(getResourceId(iconName)),
                    contentDescription = "",
                    modifier = Modifier.size(32.dp),
                )
            }
        },
        trailingIcon = {
            if (selected) {
                Icon(
                    painter = painterResource(AppIcon.ic_btn_check),
                    contentDescription = "",
                    modifier = Modifier.size(20.dp),
                    tint = colorScheme.primary,
                )
            } else {
                Spacer(Modifier.size(20.dp))
            }
        },
        onClick = onClick,
    )
}

fun Category.iconNameOrDefault(): String = iconName.ifEmpty {
    when (type) {
        CategoryType.EXPENSE -> DEFAULT_EXPENSE_ICON_NAME
        CategoryType.INCOME -> DEFAULT_INCOME_ICON_NAME
    }
}
