package ru.glockapps.whereismymoney.common.composable

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarColors
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import ru.glockapps.whereismymoney.common.theme.Typography

@Composable
fun BasicToolbar(
    @StringRes title: Int,
    actions:
    @Composable (RowScope.() -> Unit) = {},
) {
    val text = stringResource(title)
    BasicToolbar(text, actions)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BasicToolbar(
    title: String,
    actions: @Composable (RowScope.() -> Unit) = {},
) {
    CenterAlignedTopAppBar(
        title = { Text(title, style = Typography.titleLarge) },
        colors = TopAppBarColors(
            containerColor = colorScheme.primaryContainer,
            actionIconContentColor = colorScheme.primary,
            titleContentColor = colorScheme.primary,
            subtitleContentColor = colorScheme.primary,
            navigationIconContentColor = colorScheme.primary,
            scrolledContainerColor = colorScheme.primaryContainer,
        ),
        actions = actions,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActionToolbar(
    @StringRes title: Int,
    @DrawableRes endActionIcon: Int,
    @StringRes endActionDescription: Int,
    modifier: Modifier,
    endAction: () -> Unit,
    actions: @Composable (RowScope.() -> Unit) = {},
) {
    CenterAlignedTopAppBar(
        title = { Text(stringResource(title), style = Typography.titleLarge) },
        colors = TopAppBarColors(
            containerColor = colorScheme.primaryContainer,
            actionIconContentColor = colorScheme.primary,
            titleContentColor = colorScheme.primary,
            subtitleContentColor = colorScheme.primary,
            navigationIconContentColor = colorScheme.primary,
            scrolledContainerColor = colorScheme.primaryContainer,
        ),
        navigationIcon = {
            Box(modifier) {
                IconButton(onClick = endAction) {
                    Icon(painter = painterResource(endActionIcon), contentDescription = stringResource(endActionDescription))
                }
            }
        },
        actions = actions,
    )
}
