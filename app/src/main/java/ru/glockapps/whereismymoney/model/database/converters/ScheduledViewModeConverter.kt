package ru.glockapps.whereismymoney.model.database.converters

import androidx.room.TypeConverter
import ru.glockapps.whereismymoney.model.enums.settings.ScheduledViewMode

class ScheduledViewModeConverter {
    @TypeConverter
    fun fromScheduledViewMode(value: ScheduledViewMode): String = value.name

    @TypeConverter
    fun toScheduledViewMode(value: String): ScheduledViewMode = ScheduledViewMode.valueOf(value)
}
