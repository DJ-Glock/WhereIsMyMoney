package ru.glockapps.whereismymoney.screens.settings

import ru.glockapps.whereismymoney.model.database.entities.Settings

data class SettingsState(
    val settings: Settings = Settings(),
)
