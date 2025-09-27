package ru.glockapps.whereismymoney.model.database.entities

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.fromColorLong
import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import ru.glockapps.whereismymoney.model.enums.category.CategoryType

@Entity(
    tableName = "CATEGORY",
    indices = [Index("NAME"), Index("PARENT_CATEGORY_ID")]
)
data class Category(
    @PrimaryKey(true) @ColumnInfo("ID") val id: Int = 0,
    @ColumnInfo("NAME") val name: String = "",
    @ColumnInfo("TYPE") val type: CategoryType = CategoryType.EXPENSE,
    @ColumnInfo("PARENT_CATEGORY_ID") val parentCategoryId: Int? = null,
    @ColumnInfo("POSITION") val position: Int = 0,
    @ColumnInfo("ICON_NAME") val iconName: String = "",
    @ColumnInfo("COLOR") val colorLong: Long = 0,
    @ColumnInfo("ARCHIVED") val archived: Boolean = false,
) {
    val color: Color
        get() = Color.fromColorLong(colorLong)
}
