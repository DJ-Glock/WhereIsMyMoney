package ru.glockapps.whereismymoney.model.database.converters

import androidx.room.TypeConverter
import ru.glockapps.whereismymoney.model.enums.settings.MainScreen

class MainScreenConverter {
    @TypeConverter
    fun fromMainScreen(value: MainScreen): String = value.name

    @TypeConverter
    fun toMainScreen(value: String): MainScreen = MainScreen.valueOf(value)
}
