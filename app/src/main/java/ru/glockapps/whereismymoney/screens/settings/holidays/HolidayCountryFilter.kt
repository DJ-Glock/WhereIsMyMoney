package ru.glockapps.whereismymoney.screens.settings.holidays

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import ru.glockapps.whereismymoney.common.models.impl.GenericDropdownListItem
import ru.glockapps.whereismymoney.common.theme.Gold
import ru.glockapps.whereismymoney.common.theme.Typography
import ru.glockapps.whereismymoney.R.drawable as AppIcon
import ru.glockapps.whereismymoney.R.string as AppText

@Composable
internal fun HolidayCountryFilter(
    countries: List<GenericDropdownListItem>,
    available: Set<String>,
    selectedCodes: Set<String>,
    onApply: (Set<String>) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf(emptySet<String>()) }
    Box {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                .clickable(enabled = available.isNotEmpty(), role = Role.Button) {
                    draft = selectedCodes
                    expanded = true
                },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                stringResource(AppText.accounts_add_account_country),
                style = Typography.labelLarge,
                modifier = Modifier.weight(1f, fill = false),
            )
            Icon(
                painterResource(AppIcon.ic_btn_filter),
                contentDescription = stringResource(AppText.holiday_country_filter),
                modifier = Modifier.size(20.dp),
                tint = when {
                    available.isEmpty() -> colorScheme.onSurface.copy(alpha = 0.38f)
                    selectedCodes != available -> Gold
                    else -> colorScheme.primary
                },
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.width(280.dp),
        ) {
            val options = remember(countries, available) {
                val names = countries.associate { it.value as String to it.key }
                names.filterKeys { it in available } + (available - names.keys).associateWith { it }
            }
            CountryFilterItem(stringResource(AppText.filter_all_countries), draft == available) {
                draft = available
            }
            HorizontalDivider()
            Column(Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
                options.forEach { (code, name) ->
                    val checked = code in draft
                    CountryFilterItem(name, checked) {
                        draft = if (checked) draft - code else draft + code
                    }
                }
            }
            HorizontalDivider()
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                TextButton(onClick = { draft = emptySet() }) {
                    Text(stringResource(AppText.statistics_filter_clear))
                }
                TextButton(
                    enabled = draft.isNotEmpty(),
                    onClick = {
                        onApply(draft)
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
private fun CountryFilterItem(name: String, checked: Boolean, onClick: () -> Unit) {
    DropdownMenuItem(
        modifier = Modifier.semantics { selected = checked },
        text = { Text(name) },
        trailingIcon = {
            if (checked) {
                Icon(
                    painterResource(AppIcon.ic_btn_check),
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = colorScheme.primary,
                )
            }
        },
        onClick = onClick,
    )
}
