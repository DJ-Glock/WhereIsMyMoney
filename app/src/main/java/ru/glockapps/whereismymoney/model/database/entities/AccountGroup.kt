package ru.glockapps.whereismymoney.model.database.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity("ACCOUNT_GROUP")
data class AccountGroup(
    @PrimaryKey(true) @ColumnInfo("ID") val id: Int = 0,
    @ColumnInfo("NAME") val name: String = "",
    @ColumnInfo("POSITION") val position: Int = 0,
    @ColumnInfo(name = "MINIMIZED", defaultValue = "0") val minimized: Boolean = false,
)
