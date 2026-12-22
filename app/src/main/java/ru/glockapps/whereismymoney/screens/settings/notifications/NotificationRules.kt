package ru.glockapps.whereismymoney.screens.settings.notifications

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import ru.glockapps.whereismymoney.common.composable.BasicTextButton
import ru.glockapps.whereismymoney.common.composable.DropdownSelector
import ru.glockapps.whereismymoney.common.composable.RemoveConfirmationDialog
import ru.glockapps.whereismymoney.common.models.impl.GenericDropdownListItem
import ru.glockapps.whereismymoney.common.theme.Typography
import ru.glockapps.whereismymoney.common.theme.WhereIsMyMoneyTheme
import ru.glockapps.whereismymoney.model.database.entities.Category
import ru.glockapps.whereismymoney.model.database.entities.NotificationRule
import ru.glockapps.whereismymoney.model.database.entities.expenseSelection
import ru.glockapps.whereismymoney.model.notifications.ruleAlternatives
import ru.glockapps.whereismymoney.R.drawable as AppIcon
import ru.glockapps.whereismymoney.R.string as AppText

internal fun LazyListScope.notificationRules(state: NotificationRulesState, onEvent: (NotificationRuleEvent) -> Unit) {
    item {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(AppText.notification_rules), style = Typography.titleMedium)
            val canAdd = state.options(null).isNotEmpty()
            Text(
                stringResource(if (canAdd) AppText.rule_hint else AppText.rule_no_categories),
                style = Typography.bodySmall,
                color = colorScheme.onSurfaceVariant,
            )
            BasicTextButton(AppText.rule_add, Modifier.fillMaxWidth(), enabled = canAdd) {
                onEvent(NotificationRuleEvent.Edit(NotificationRule(pattern = "", categoryId = 0)))
            }
        }
    }

    itemsIndexed(state.rules, key = { _, rule -> rule.id }) { index, rule ->
        val selection = state.categories.expenseSelection(rule.categoryId, rule.subcategoryId)
        Card(Modifier.fillMaxWidth().animateItem()) {
            Row(
                modifier = Modifier.fillMaxWidth()
                    .clickable(onClickLabel = stringResource(AppText.rule_edit)) {
                        onEvent(NotificationRuleEvent.Edit(rule))
                    }
                    .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text("${index + 1}.", style = Typography.titleMedium, color = colorScheme.primary)
                Column(Modifier.weight(1f).padding(horizontal = 4.dp)) {
                    Text(rule.pattern, style = Typography.titleMedium)
                    Text(
                        selection?.label ?: stringResource(AppText.rule_unavailable),
                        style = Typography.bodyMedium,
                        color = if (selection == null) colorScheme.error else colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    enabled = index > 0,
                    onClick = { onEvent(NotificationRuleEvent.Move(rule.id, up = true)) },
                ) {
                    Icon(painterResource(AppIcon.ic_btn_up), stringResource(AppText.rule_up), Modifier.size(20.dp))
                }
                IconButton(
                    enabled = index < state.rules.lastIndex,
                    onClick = { onEvent(NotificationRuleEvent.Move(rule.id, up = false)) },
                ) {
                    Icon(painterResource(AppIcon.ic_btn_down), stringResource(AppText.rule_down), Modifier.size(20.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NotificationRuleDialog(state: NotificationRulesState, onEvent: (NotificationRuleEvent) -> Unit) {
    val rule = state.editing ?: return
    var pattern by rememberSaveable(rule.id) { mutableStateOf(rule.pattern) }
    var parentId by rememberSaveable(rule.id) { mutableIntStateOf(rule.categoryId) }
    var childId by rememberSaveable(rule.id) { mutableStateOf(rule.subcategoryId) }
    var deleting by rememberSaveable(rule.id) { mutableStateOf(false) }
    val parents = state.options(null).map { GenericDropdownListItem(it.name, it.id) }
    val parent = parents.firstOrNull { it.value == parentId }
    val children = state.options(parentId).map { GenericDropdownListItem(it.name, it.id) }
    val none = GenericDropdownListItem(stringResource(AppText.rule_no_child), 0)
    val child = children.firstOrNull { it.value == childId }
    val valid = parent != null && (childId == null || child != null)
    val close = { onEvent(NotificationRuleEvent.Edit(null)) }

    if (deleting) {
        RemoveConfirmationDialog(
            title = stringResource(AppText.rule_delete),
            description = rule.pattern,
            onDismissRequest = { deleting = false },
            onConfirmation = { onEvent(NotificationRuleEvent.Delete(rule.id)) },
            timer = 0,
        )
        return
    }

    AlertDialog(
        onDismissRequest = close,
        title = { Text(stringResource(if (rule.id == 0) AppText.rule_add else AppText.rule_edit)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = pattern,
                    onValueChange = { pattern = it },
                    label = { Text(stringResource(AppText.rule_pattern)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                DropdownSelector(
                    label = AppText.rule_category,
                    options = parents,
                    selection = parent ?: GenericDropdownListItem(stringResource(AppText.select_category), 0),
                    modifier = Modifier.fillMaxWidth(),
                    enabled = parents.isNotEmpty(),
                    onNewValue = {
                        parentId = it.value as Int
                        childId = null
                    },
                )
                DropdownSelector(
                    label = AppText.rule_subcategory,
                    options = listOf(none) + children,
                    selection = child ?: none,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = parent != null && (children.isNotEmpty() || childId != null),
                    onNewValue = { childId = (it.value as Int).takeUnless { id -> id == 0 } },
                )
                if (parentId != 0 && !valid) {
                    Text(stringResource(AppText.rule_unavailable), color = colorScheme.error)
                }
                if (rule.id != 0) {
                    TextButton(onClick = { deleting = true }) {
                        Text(stringResource(AppText.context_menu_remove), color = colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            BasicTextButton(AppText.save, enabled = pattern.ruleAlternatives().any() && valid) {
                onEvent(NotificationRuleEvent.Save(rule.copy(pattern = pattern, categoryId = parentId, subcategoryId = childId)))
            }
        },
        dismissButton = { BasicTextButton(AppText.cancel, action = close) },
    )
}

@Preview(locale = "ru", widthDp = 360, showBackground = true)
@Composable
private fun NotificationRulesPreview() {
    val categories = listOf(
        Category(1, "Покупки"),
        Category(2, "Электроника", parentCategoryId = 1),
        Category(3, "Прочее"),
    )
    val state = NotificationRulesState(
        categories = categories.associateBy { it.id },
        rules = listOf(NotificationRule(1, "PAYPAL *EBAY", 1, 2), NotificationRule(2, "PAYPAL", 3)),
    )
    WhereIsMyMoneyTheme {
        LazyColumn(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            notificationRules(state) {}
        }
    }
}
