package ru.glockapps.whereismymoney.model.api

import kotlinx.serialization.Serializable

@Serializable
data class FxRateData(val date: String, val base: String, val quote: String, val rate: Double)
