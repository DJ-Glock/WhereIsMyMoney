package ru.glockapps.whereismymoney.common.composable

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import ru.glockapps.whereismymoney.common.models.impl.GenericDropdownListItem
import java.text.Collator
import java.util.Locale
import ru.glockapps.whereismymoney.R.string as AppText

@Composable
internal fun rememberCountryOptions(): List<GenericDropdownListItem> {
    val locale = LocalConfiguration.current.locales[0]
    val unset = stringResource(AppText.accounts_add_account_country_unset)
    return remember(locale, unset) { countryOptions(locale, unset) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CountrySelector(
    countryCode: String?,
    usedCountryCodes: Set<String>,
    modifier: Modifier = Modifier,
    countries: List<GenericDropdownListItem> = rememberCountryOptions(),
    compact: Boolean = false,
    enabled: Boolean = true,
    onSelect: (String?) -> Unit,
) {
    val menu = remember(countries, usedCountryCodes) { groupCountryOptions(countries, usedCountryCodes) }
    DropdownSelector(
        label = AppText.accounts_add_account_country,
        options = menu.options,
        dividerBeforeIndex = menu.dividerBeforeIndex,
        compact = compact,
        enabled = enabled,
        selection = countries.firstOrNull { it.value == countryCode } ?: countries.first(),
        modifier = modifier,
        onNewValue = { onSelect((it.value as String).ifEmpty { null }) },
    )
}

internal fun countryOptions(locale: Locale, unset: String): List<GenericDropdownListItem> {
    val language = if (locale.language == "ru") locale else Locale.ENGLISH
    val collator = Collator.getInstance(language)
    val countries = Locale.getISOCountries().map { code ->
        val name = Locale.Builder().setRegion(code).build().getDisplayCountry(language)
        GenericDropdownListItem(name, code)
    }.sortedWith(compareBy(collator) { it.key })
    return listOf(GenericDropdownListItem(unset, "")) + countries
}

internal data class CountryMenu(
    val options: List<GenericDropdownListItem>,
    val dividerBeforeIndex: Int? = null,
)

internal fun groupCountryOptions(
    countries: List<GenericDropdownListItem>,
    usedCodes: Set<String>,
): CountryMenu {
    if (usedCodes.isEmpty()) return CountryMenu(countries)

    val unset = countries.first()
    val (used, others) = countries.drop(1).partition { it.value as String in usedCodes }
    if (used.isEmpty() || others.isEmpty()) return CountryMenu(countries)

    return CountryMenu(listOf(unset) + used + others, dividerBeforeIndex = 1 + used.size)
}
