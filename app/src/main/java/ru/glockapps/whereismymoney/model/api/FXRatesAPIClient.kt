package ru.glockapps.whereismymoney.model.api

import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.util.logging.Logger
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FXRatesAPIClient @Inject constructor() : FxRatesApi {
    private val client = HttpClient(CIO)
    val json = Json { ignoreUnknownKeys = true }

    override suspend fun getRates(date: LocalDate, baseCcySymbol: String): Map<String, Double> {
        val requestUrl = getRequestUrl(date, baseCurrency = baseCcySymbol)
        logger.info("Requesting data from API: $requestUrl")

        val response = client.get(requestUrl)
        logger.info("Request result: ${response.status}")

        if (response.status != HttpStatusCode.OK) {
            throw Error("Failed to get data from FXRates API: ${response.status} ${response.bodyAsText()}")
        }

        val rates = mutableMapOf<String, Double>()
        try {
            json.decodeFromString<List<FxRateData>>(response.bodyAsText())
                // Filter out cryptocurrencies
                .filter { it.quote.length == 3 }
                .forEach {
                rates[it.quote] = it.rate
            }
        } catch (e: Exception) {
            throw Error("Unable to serialize FxRates: ${e.localizedMessage}")
        }

        return rates
    }

    companion object {
        private val logger = Logger.getLogger(this::class.java.name)
        private const val BASE_URL = "https://api.frankfurter.dev"

        private fun getRequestUrl(date: LocalDate, baseCurrency: String) =
            "$BASE_URL/v2/rates?date=$date&base=$baseCurrency"
    }
}
