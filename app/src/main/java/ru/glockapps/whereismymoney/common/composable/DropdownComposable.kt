package ru.glockapps.whereismymoney.common.composable

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import ru.glockapps.whereismymoney.common.models.DropdownListItem
import ru.glockapps.whereismymoney.common.theme.Typography

@Composable
@ExperimentalMaterial3Api
fun DropdownSelector(
    @StringRes label: Int,
    options: List<DropdownListItem>,
    selection: DropdownListItem,
    modifier: Modifier,
    colors: TextFieldColors = TextFieldDefaults.colors(),
    enabled: Boolean = true,
    dividerBeforeIndex: Int? = null,
    compact: Boolean = false,
    onNewValue: (DropdownListItem) -> Unit,
) {
    var isExpanded by remember { mutableStateOf(false) }

    ExposedDropdownMenuBox(
        expanded = isExpanded,
        modifier = modifier,
        onExpandedChange = { if (enabled) isExpanded = isExpanded.not() },
    ) {
        val anchor = Modifier
            .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, enabled)
            .fillMaxWidth()
        if (compact) {
            Row(
                modifier = anchor.heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(selection.key, modifier = Modifier.weight(1f), style = Typography.bodyMedium)
                ExposedDropdownMenuDefaults.TrailingIcon(isExpanded)
            }
        } else {
            TextField(
                modifier = anchor,
                enabled = enabled,
                readOnly = true,
                value = selection.key,
                onValueChange = {},
                label = { Text(stringResource(label), style = Typography.bodySmall) },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(isExpanded) },
                colors = colors,
            )
        }

        ExposedDropdownMenu(
            expanded = isExpanded,
            onDismissRequest = { isExpanded = false },
            matchAnchorWidth = !compact,
        ) {
            options.forEachIndexed { index, selectionOption ->
                if (index == dividerBeforeIndex) HorizontalDivider()
                DropdownMenuItem(
                    {
                        Text(text = selectionOption.key, style = Typography.bodyMedium)
                    },
                    onClick = {
                        onNewValue(selectionOption)
                        isExpanded = false
                    },
                )
            }
        }
    }
}
