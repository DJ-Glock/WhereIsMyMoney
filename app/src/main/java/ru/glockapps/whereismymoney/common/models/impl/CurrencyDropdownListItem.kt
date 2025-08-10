package ru.glockapps.cafemanager.common.models.impl

import ru.glockapps.whereismymoney.common.models.DropdownListItem
import java.util.Currency

class CurrencyDropdownListItem(currency: Currency) : DropdownListItem(currency.displayName, currency)
