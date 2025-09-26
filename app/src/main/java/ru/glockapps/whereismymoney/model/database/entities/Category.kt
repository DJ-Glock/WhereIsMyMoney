package ru.glockapps.whereismymoney.model.database.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import ru.glockapps.whereismymoney.model.defaults.Constants.EMPTY_STRING
import ru.glockapps.whereismymoney.model.enums.category.CategoryType

@Entity(
    tableName = "CATEGORY",
    indices = [Index("NAME"), Index("PARENT_CATEGORY_ID")]
)
data class Category(
    @PrimaryKey(true) @ColumnInfo("ID") val id: Int = 0,
    @ColumnInfo("NAME") val name: String = EMPTY_STRING,
    @ColumnInfo("TYPE") val type: CategoryType = CategoryType.EXPENSE,
    @ColumnInfo("PARENT_CATEGORY_ID") val parentCategoryId: Int? = null,
    @ColumnInfo("POSITION") val position: Int = 0,
    @ColumnInfo("ICON_NAME") val iconName: String = EMPTY_STRING,
    @ColumnInfo("COLOR") val colorLong: Long = 0,
    @ColumnInfo("ARCHIVED") val archived: Boolean = false,
)
