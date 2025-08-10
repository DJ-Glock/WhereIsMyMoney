package ru.glockapps.whereismymoney.common.composable

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import ru.glockapps.whereismymoney.common.theme.Typography
import ru.glockapps.whereismymoney.common.theme.WhereIsMyMoneyTheme
import ru.glockapps.whereismymoney.R.string as AppText

@Composable
fun SimpleInputStringDialog(
    title: String,
    placeholder: String,
    description: String? = null,
    onDismissRequest: () -> Unit,
    onConfirmation: (newValue: String) -> Unit,
    originalValue: String = "",
) {
    val focusRequester = remember { FocusRequester() }
    var textFieldFocused by remember { mutableStateOf(false) }
    val textFieldValue = remember { mutableStateOf(TextFieldValue(originalValue, TextRange(originalValue.length))) }

    Dialog(
        onDismissRequest = { textFieldFocused = false },
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            shape = RoundedCornerShape(16.dp),
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(8.dp),
            ) {
                Text(
                    text = title,
                    style = Typography.titleLarge,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(8.dp, 8.dp),
                    textAlign = TextAlign.Center,
                )
                description?.let { description ->
                    Text(
                        text = description,
                        style = Typography.bodyLarge,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(8.dp, 8.dp),
                        textAlign = TextAlign.Justify,
                    )
                }

                val fieldModifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp, 8.dp)
                    .focusRequester(focusRequester)
                    .onGloballyPositioned {
                        if (!textFieldFocused) {
                            focusRequester.requestFocus()
                            textFieldFocused = true
                        }
                    }

                BasicTextField(
                    text = placeholder,
                    value = textFieldValue.value,
                    onNewValue = {
                        textFieldValue.value = TextFieldValue(it, TextRange(it.length))
                    },
                    modifier = fieldModifier,
                )

                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(8.dp, 8.dp),
                ) {
                    Column {
                        BasicButton(text = AppText.cancel, modifier = Modifier) {
                            textFieldFocused = false
                            onDismissRequest()
                        }
                    }
                    Column {
                        BasicButton(text = AppText.confirm, modifier = Modifier) {
                            textFieldFocused = false
                            onConfirmation(textFieldValue.value.text)
                        }
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun SimpleRenameDialogPreview() {
    WhereIsMyMoneyTheme {
        SimpleInputStringDialog(
            title = "Input something",
            description = "Optional description",
            placeholder = "Group",
            onDismissRequest = { },
            onConfirmation = { _ -> },
        )
    }
}
