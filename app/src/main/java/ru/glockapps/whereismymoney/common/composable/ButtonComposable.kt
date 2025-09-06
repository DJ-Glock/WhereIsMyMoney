package ru.glockapps.whereismymoney.common.composable

import androidx.annotation.StringRes
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import ru.glockapps.whereismymoney.common.theme.Typography

@Composable
fun BasicTextButton(@StringRes text: Int, modifier: Modifier = Modifier, enabled: Boolean = true, action: () -> Unit) {
    TextButton(onClick = action, modifier = modifier, enabled = enabled) {
        Text(text = stringResource(text), style = Typography.bodyLarge, textAlign = TextAlign.Center)
    }
}

@Composable
fun BasicButton(
    @StringRes text: Int,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: ButtonColors = ButtonDefaults.buttonColors(),
    action: () -> Unit
) {
    Button(
        onClick = action,
        modifier = modifier,
        colors = colors,
        enabled = enabled
    ) {
        Text(text = stringResource(text), style = Typography.bodyLarge)
    }
}

@Composable
fun BasicButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: ButtonColors = ButtonDefaults.buttonColors(),
    action: () -> Unit
) {
    Button(
        onClick = action,
        modifier = modifier,
        colors = colors,
        enabled = enabled
    ) {
        Text(text = text, style = Typography.bodyLarge)
    }
}
