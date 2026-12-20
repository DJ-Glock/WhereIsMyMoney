package ru.glockapps.whereismymoney.common.composable

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
import ru.glockapps.whereismymoney.common.ext.withoutForbiddenChars
import ru.glockapps.whereismymoney.common.theme.Typography
import ru.glockapps.whereismymoney.common.theme.WhereIsMyMoneyTheme
import ru.glockapps.whereismymoney.common.ui.Constants
import ru.glockapps.whereismymoney.R.drawable as AppIcon
import ru.glockapps.whereismymoney.R.string as AppText

@Composable
fun AutoCompleteTextField(
    originalValue: String,
    suggestionsList: List<String>,
    placeholder: String,
    onNewValue: (String) -> Unit,
    maximumLength: Int = Constants.DEFAULT_MAX_TEXT_FIELD_LENGTH,
) {
    var category by remember {
        mutableStateOf(originalValue)
    }

    val heightTextFields by remember {
        mutableStateOf(55.dp)
    }

    var textFieldSize by remember {
        mutableStateOf(Size.Zero)
    }

    var expanded by remember {
        mutableStateOf(false)
    }
    val interactionSource = remember {
        MutableInteractionSource()
    }

    Column(
        modifier = Modifier
            .padding(0.dp, 4.dp)
            .fillMaxWidth()
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    expanded = false
                },
            ),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(modifier = Modifier.fillMaxWidth()) {
                TextField(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(heightTextFields)
                        .onGloballyPositioned { coordinates ->
                            textFieldSize = coordinates.size.toSize()
                        },
                    value = category,
                    onValueChange = {
                        val value = it.withoutForbiddenChars().take(maximumLength)
                        category = value
                        expanded = true
                        onNewValue(value)
                    },
                    placeholder = { Text(placeholder, style = Typography.bodyLarge) },
                    colors = TextFieldDefaults.colors(
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                    ),
                    textStyle = TextStyle(
                        fontSize = 16.sp,
                    ),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Done,
                    ),
                    singleLine = true,
                    trailingIcon = {
                        IconButton(onClick = { expanded = expanded.not() }) {
                            Icon(
                                modifier = Modifier.size(24.dp),
                                painter = painterResource(AppIcon.ic_btn_arrow_down),
                                contentDescription = stringResource(
                                    if (expanded) AppText.hide_suggestions else AppText.show_suggestions,
                                ),
                                tint = Color.Black,
                            )
                        }
                    },
                )
            }

            AnimatedVisibility(visible = expanded) {
                Card(
                    modifier = Modifier
                        .padding(horizontal = 5.dp)
                        .width(textFieldSize.width.dp),
                    shape = RoundedCornerShape(4.dp),
                ) {
                    LazyColumn(
                        modifier = Modifier.height(150.dp),
                    ) {
                        if (category.isNotEmpty()) {
                            items(
                                suggestionsList.filter {
                                    it.lowercase()
                                        .contains(category.lowercase()) ||
                                        it.lowercase().contains("others")
                                }.sorted(),
                            ) {
                                ItemsCategory(title = it) { title ->
                                    category = title
                                    expanded = false
                                    onNewValue(title)
                                }
                            }
                        } else {
                            items(
                                suggestionsList.sorted(),
                            ) {
                                ItemsCategory(title = it) { title ->
                                    category = title
                                    expanded = false
                                    onNewValue(title)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ItemsCategory(title: String, onSelect: (String) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                onSelect(title)
            }
            .padding(10.dp),
    ) {
        Text(text = title, style = Typography.bodyLarge)
    }
}

@Preview(showBackground = true)
@Composable
fun AlertDialogExamplePreview() {
    WhereIsMyMoneyTheme(darkTheme = false) {
        AutoCompleteTextField(
            originalValue = "Beer",
            suggestionsList = listOf("Soft drinks", "Hot drinks", "Beer", "Wine"),
            placeholder = "Category",
            onNewValue = { },
        )
    }
}
