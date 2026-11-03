package ru.glockapps.whereismymoney.model.rest_api

import java.time.LocalDate

/** Source of FX rates, implemented by [FXRatesAPIClient]; replaced with a fake in tests */
interface FxRatesApi {
    /** Rates of [baseCcySymbol] to other currencies for [date]: currency code to rate */
    suspend fun getRates(date: LocalDate, baseCcySymbol: String): Map<String, Double>
}
