package ru.glockapps.whereismymoney.screens.settings

import ru.glockapps.whereismymoney.model.database.entities.FxRateOverride
import ru.glockapps.whereismymoney.model.database.entities.Settings
import java.util.Currency

data class SettingsState(
    val settings: Settings = Settings(),
    val fxRateOverrides: List<FxRateOverride> = emptyList(),
    val fxRateOverrideDraft: FxRateOverrideDraft? = null,
)

/** Row of the manual rates table being added (id = null) or edited */
data class FxRateOverrideDraft(
    val id: Int? = null,
    val baseCcy: Currency,
    val targetCcy: Currency,
    val rate: String = "",
    val rateOnly: Boolean = false,
)
