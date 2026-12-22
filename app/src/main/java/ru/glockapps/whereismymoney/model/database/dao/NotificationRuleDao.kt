package ru.glockapps.whereismymoney.model.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import ru.glockapps.whereismymoney.model.database.entities.Category
import ru.glockapps.whereismymoney.model.database.entities.ExpenseSelection
import ru.glockapps.whereismymoney.model.database.entities.NotificationRule
import ru.glockapps.whereismymoney.model.database.entities.expenseSelection
import ru.glockapps.whereismymoney.model.notifications.normalizedNotificationText
import ru.glockapps.whereismymoney.model.notifications.ruleAlternatives

private const val ORDERED_RULES = "SELECT * FROM NOTIFICATION_RULE ORDER BY PRIORITY, ID"

@Dao
abstract class NotificationRuleDao {
    @Query(ORDERED_RULES)
    abstract fun observeRules(): Flow<List<NotificationRule>>

    @Query(ORDERED_RULES)
    protected abstract suspend fun orderedRules(): List<NotificationRule>

    @Query("SELECT * FROM CATEGORY WHERE ID = :parentId OR ID = :childId")
    protected abstract suspend fun categories(parentId: Int, childId: Int?): List<Category>

    suspend fun selection(parentId: Int, childId: Int?): ExpenseSelection? =
        categories(parentId, childId).associateBy { it.id }.expenseSelection(parentId, childId)

    @Insert
    protected abstract suspend fun insert(rule: NotificationRule)

    @Update
    protected abstract suspend fun update(rules: List<NotificationRule>)

    @Query("DELETE FROM NOTIFICATION_RULE WHERE ID = :id")
    abstract suspend fun delete(id: Int)

    @Transaction
    open suspend fun save(id: Int?, pattern: String, categoryId: Int, subcategoryId: Int?): Boolean {
        val phrase = pattern.trim()
        if (phrase.ruleAlternatives().none() || selection(categoryId, subcategoryId) == null) return false
        val rules = orderedRules()
        if (id == null) {
            val priority = (rules.lastOrNull()?.priority ?: 0L) + 1
            insert(NotificationRule(pattern = phrase, categoryId = categoryId, subcategoryId = subcategoryId, priority = priority))
        } else {
            val rule = rules.firstOrNull { it.id == id } ?: return false
            update(listOf(rule.copy(pattern = phrase, categoryId = categoryId, subcategoryId = subcategoryId)))
        }
        return true
    }

    @Transaction
    open suspend fun move(id: Int, up: Boolean) {
        val rules = orderedRules()
        val index = rules.indexOfFirst { it.id == id }
        if (index < 0) return
        val current = rules[index]
        val neighbor = rules.getOrNull(if (up) index - 1 else index + 1) ?: return
        update(listOf(current.copy(priority = neighbor.priority), neighbor.copy(priority = current.priority)))
    }

    @Transaction
    open suspend fun match(message: String): NotificationRule? {
        val text = message.normalizedNotificationText()
        return orderedRules().firstOrNull { rule ->
            rule.pattern.ruleAlternatives().any { text.contains(it, ignoreCase = true) } &&
                selection(rule.categoryId, rule.subcategoryId) != null
        }
    }
}
