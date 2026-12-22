package ru.glockapps.whereismymoney.model.database.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import ru.glockapps.whereismymoney.model.enums.category.CategoryType

@Entity(
    tableName = "NOTIFICATION_RULE",
    foreignKeys = [
        ForeignKey(
            entity = Category::class,
            parentColumns = ["ID"],
            childColumns = ["CATEGORY_ID"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = Category::class,
            parentColumns = ["ID"],
            childColumns = ["SUBCATEGORY_ID"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("CATEGORY_ID"), Index("SUBCATEGORY_ID")],
)
data class NotificationRule(
    @PrimaryKey(autoGenerate = true) @ColumnInfo("ID") val id: Int = 0,
    @ColumnInfo("PATTERN") val pattern: String,
    @ColumnInfo("CATEGORY_ID") val categoryId: Int,
    @ColumnInfo("SUBCATEGORY_ID") val subcategoryId: Int? = null,
    @ColumnInfo("PRIORITY") val priority: Long = 0,
)

data class ExpenseSelection(val parent: Category, val child: Category?) {
    val label: String get() = if (child == null) parent.name else "${parent.name} › ${child.name}"
}

// Categories can be archived or moved after the rule or draft was created.
fun Map<Int, Category>.expenseSelection(parentId: Int?, childId: Int?): ExpenseSelection? {
    val parent = this[parentId] ?: return null
    if (parent.archived || parent.type != CategoryType.EXPENSE || parent.parentCategoryId != null) return null
    if (childId == null) return ExpenseSelection(parent, null)
    val child = this[childId] ?: return null
    if (child.archived || child.type != CategoryType.EXPENSE || child.parentCategoryId != parent.id) return null
    return ExpenseSelection(parent, child)
}
