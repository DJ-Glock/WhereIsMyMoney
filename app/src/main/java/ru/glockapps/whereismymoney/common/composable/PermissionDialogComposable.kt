package ru.glockapps.whereismymoney.common.composable

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import ru.glockapps.whereismymoney.common.theme.Typography
import ru.glockapps.whereismymoney.R.string as AppText

@Composable
fun PermissionDialog(onRequestPermission: () -> Unit) {
    var showWarningDialog by remember { mutableStateOf(true) }

    if (showWarningDialog) {
        AlertDialog(
            modifier = Modifier
                .wrapContentWidth()
                .wrapContentHeight(),
            title = { Text(stringResource(id = AppText.notification_permission_title), style = Typography.titleLarge) },
            text = {
                Text(stringResource(id = AppText.notification_permission_description), style = Typography.bodyLarge)
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRequestPermission()
                        showWarningDialog = false
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp, 8.dp, 16.dp, 0.dp),
                    colors = ButtonDefaults.buttonColors(),
                ) { Text(text = stringResource(AppText.request_notification_permission), style = Typography.bodyLarge) }
            },
            onDismissRequest = { },
        )
    }
}

@Composable
fun RationaleDialog() {
    var showWarningDialog by remember { mutableStateOf(true) }

    if (showWarningDialog) {
        AlertDialog(
            modifier = Modifier
                .wrapContentWidth()
                .wrapContentHeight(),
            title = { Text(stringResource(id = AppText.notification_permission_title), style = Typography.titleLarge) },
            text = {
                Text(stringResource(id = AppText.notification_permission_settings), style = Typography.bodyLarge)
            },
            confirmButton = {
                TextButton(
                    onClick = { showWarningDialog = false },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp, 8.dp, 16.dp, 0.dp),
                    colors = ButtonDefaults.buttonColors(),
                ) { Text(text = stringResource(AppText.confirm), style = Typography.bodyLarge) }
            },
            onDismissRequest = { showWarningDialog = false },
        )
    }
}
