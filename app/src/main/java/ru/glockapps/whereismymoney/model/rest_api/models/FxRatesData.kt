package ru.glockapps.whereismymoney.model.rest_api.models

import kotlinx.serialization.Serializable

@Serializable
data class FxRatesData (
    val amount: Double,
    val base: String,
    val date: String,
    val rates: Map<String, Double>
)
