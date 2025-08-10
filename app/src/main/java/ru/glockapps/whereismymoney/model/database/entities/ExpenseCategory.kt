package ru.glockapps.whereismymoney.model.database.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.LocalDateTime

@Entity("EXPENSE_CATEGORY")
data class ExpenseCategory(
    @PrimaryKey(true) @ColumnInfo("ID") val id: Int = 0,
    @ColumnInfo("NAME") val name: String,
    @ColumnInfo("PARENT_CATEGORY_ID") val parentCategoryId: Int,
    @ColumnInfo("POSITION") val position: Int,
    @ColumnInfo("ICON_ID") val iconId: Int,
)
