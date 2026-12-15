package ru.glockapps.whereismymoney.common.composable

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import ru.glockapps.whereismymoney.common.ext.isBoundedDecimalInput
import ru.glockapps.whereismymoney.common.ext.withoutForbiddenChars
import ru.glockapps.whereismymoney.common.theme.Typography
import ru.glockapps.whereismymoney.common.ui.Constants.DEFAULT_MAX_NUMERIC_TEXT_FIELD_LENGTH
import ru.glockapps.whereismymoney.common.ui.Constants.DEFAULT_MAX_TEXT_FIELD_LENGTH

@Composable
fun BasicTextField(
    text: String,
    value: TextFieldValue,
    onNewValue: (String) -> Unit,
    modifier: Modifier = Modifier,
    maximumLength: Int = DEFAULT_MAX_TEXT_FIELD_LENGTH,
    minLines: Int = 1,
    maxLines: Int = 10,
    singleLine: Boolean = true,
    label: @Composable (() -> Unit)? = null,
) {
    TextField(
        singleLine = singleLine,
        modifier = modifier,
        value = TextFieldValue(value.text.take(maximumLength), TextRange(value.text.length)),
        onValueChange = { onNewValue(it.text.withoutForbiddenChars().take(maximumLength)) },
        placeholder = { Text(text, style = Typography.bodyLarge) },
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        minLines = minLines,
        maxLines = maxLines,
        colors = TextFieldDefaults.colors(),
        label = label,
    )
}

@Composable
fun NumericTextField(
    text: String,
    value: String,
    onNewValue: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    maximumLength: Int = DEFAULT_MAX_NUMERIC_TEXT_FIELD_LENGTH,
    readonly: Boolean = false,
    textStyle: TextStyle = LocalTextStyle.current,
    label: @Composable (() -> Unit)? = null,
) {
    TextField(
        singleLine = true,
        modifier = modifier,
        value = value,
        onValueChange = { input ->
            if (input.length <= maximumLength && input.isBoundedDecimalInput()) {
                onNewValue(input.withoutForbiddenChars())
            }
        },
        placeholder = { Text(text, style = Typography.bodyLarge) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        enabled = enabled,
        readOnly = readonly,
        textStyle = textStyle,
        label = label,
    )
}
