package ru.glockapps.whereismymoney.common.composable

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.delay
import ru.glockapps.whereismymoney.common.theme.Typography
import ru.glockapps.whereismymoney.common.theme.WhereIsMyMoneyTheme
import kotlin.time.Duration.Companion.seconds
import ru.glockapps.whereismymoney.R.string as AppText

@Composable
fun RemoveConfirmationDialog(
    title: String,
    description: String,
    onDismissRequest: () -> Unit,
    onConfirmation: () -> Unit,
    timer: Int = 5,
) {
    var ticks by remember { mutableIntStateOf(timer) }

    LaunchedEffect(Unit) {
        while (ticks > 0) {
            delay(1.seconds)
            ticks--
        }
    }

    Dialog(
        onDismissRequest = {},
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
                Text(
                    text = description,
                    style = Typography.bodyLarge,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(8.dp, 8.dp),
                    textAlign = TextAlign.Justify,
                )
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(8.dp, 8.dp),
                ) {
                    Column {
                        BasicButton(text = AppText.cancel, modifier = Modifier, action = {
                            onDismissRequest()
                        })
                    }
                    Column {
                        var text = stringResource(AppText.context_menu_remove)
                        var enabled = true

                        if (ticks > 0) {
                            text = "$text ($ticks)"
                            enabled = false
                        }

                        BasicButton(text = text,
                            modifier = Modifier,
                            enabled = enabled,
                            colors = ButtonDefaults.buttonColors(containerColor = colorScheme.error),
                            action = { onConfirmation() })
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun DangerousDialogPreview() {
    WhereIsMyMoneyTheme {
        RemoveConfirmationDialog(
            title = "Some custom dialog",
            description = "Please confirm. If you cancel, view will be closed. If confirm something will happen...",
            onDismissRequest = { },
            onConfirmation = { },
        )
    }
}
