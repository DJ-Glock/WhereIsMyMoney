package ru.glockapps.whereismymoney.common.composable

import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import ru.glockapps.whereismymoney.common.models.DropdownListItem
import ru.glockapps.whereismymoney.common.theme.Typography

@Composable
@ExperimentalMaterial3Api
fun DropdownSelectorNoLabel(
    options: List<DropdownListItem>,
    selection: DropdownListItem,
    modifier: Modifier,
    colors: TextFieldColors = TextFieldDefaults.colors(),
    mainTextStyle: TextStyle = Typography.bodyMedium,
    listTextStyle: TextStyle = Typography.bodyMedium,
    onNewValue: (DropdownListItem) -> Unit
) {
    var isExpanded by remember { mutableStateOf(false) }

    ExposedDropdownMenuBox(
        expanded = isExpanded,
        modifier = modifier.fillMaxHeight(),
        onExpandedChange = { isExpanded = isExpanded.not() },
    ) {
        TextField(
            modifier = Modifier
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, true)
                .fillMaxHeight(),
            readOnly = true,
            value = selection.key,
            onValueChange = {},
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(isExpanded) },
            textStyle = mainTextStyle,
            colors = colors
        )

        ExposedDropdownMenu(expanded = isExpanded, onDismissRequest = { isExpanded = false }) {
            options.forEach { selectionOption ->
                DropdownMenuItem(
                    {
                        Text(text = selectionOption.key, style = listTextStyle)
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
