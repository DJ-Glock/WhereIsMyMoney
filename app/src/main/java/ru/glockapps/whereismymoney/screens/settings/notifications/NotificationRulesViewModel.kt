package ru.glockapps.whereismymoney.screens.settings.notifications

import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import ru.glockapps.whereismymoney.common.snackbar.SnackbarManager
import ru.glockapps.whereismymoney.main.WhereIsMyMoneyViewModel
import ru.glockapps.whereismymoney.model.database.AppDatabase
import ru.glockapps.whereismymoney.model.database.entities.Category
import ru.glockapps.whereismymoney.model.database.entities.NotificationRule
import ru.glockapps.whereismymoney.model.enums.category.CategoryType
import javax.inject.Inject
import ru.glockapps.whereismymoney.R.string as AppText

data class NotificationRulesState(
    val rules: List<NotificationRule> = emptyList(),
    val categories: Map<Int, Category> = emptyMap(),
    val editing: NotificationRule? = null,
) {
    fun options(parentId: Int?): List<Category> = categories.values
        .filter { !it.archived && it.type == CategoryType.EXPENSE && it.parentCategoryId == parentId }
        .sortedBy { it.position }
}

sealed interface NotificationRuleEvent {
    data class Edit(val rule: NotificationRule?) : NotificationRuleEvent
    data class Save(val rule: NotificationRule) : NotificationRuleEvent
    data class Move(val id: Int, val up: Boolean) : NotificationRuleEvent
    data class Delete(val id: Int) : NotificationRuleEvent
}

@HiltViewModel
class NotificationRulesViewModel @Inject constructor(database: AppDatabase) : WhereIsMyMoneyViewModel(database) {
    private val dao = database.notificationRuleDao()
    private val editing = MutableStateFlow<NotificationRule?>(null)

    val state = combine(
        dao.observeRules(),
        database.categoryDao().selectAllCategories(),
        editing,
    ) { rules, categories, editor ->
        NotificationRulesState(rules, categories.associateBy { it.id }, editor)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), NotificationRulesState())

    fun onEvent(event: NotificationRuleEvent) {
        when (event) {
            is NotificationRuleEvent.Edit -> editing.value = event.rule
            is NotificationRuleEvent.Move -> launchCatching { dao.move(event.id, event.up) }
            is NotificationRuleEvent.Delete -> launchOnce(event) {
                dao.delete(event.id)
                if (editing.value?.id == event.id) editing.value = null
            }
            is NotificationRuleEvent.Save -> launchOnce(event) {
                val rule = event.rule
                val id = rule.id.takeIf { it != 0 }
                if (dao.save(id, rule.pattern, rule.categoryId, rule.subcategoryId)) {
                    if (editing.value?.id == rule.id) editing.value = null
                } else {
                    SnackbarManager.showMessage(AppText.rule_unavailable)
                }
            }
        }
    }
}
