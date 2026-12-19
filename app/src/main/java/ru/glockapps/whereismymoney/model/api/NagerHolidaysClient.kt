package ru.glockapps.whereismymoney.model.api

import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

fun interface HolidaysApi {
    suspend fun getDates(countryCode: String, year: Int): List<LocalDate>
}

@Singleton
class NagerHolidaysClient @Inject constructor() : HolidaysApi {
    private val client by lazy {
        HttpClient(CIO) {
            install(HttpTimeout) { requestTimeoutMillis = 20_000 }
        }
    }

    override suspend fun getDates(countryCode: String, year: Int): List<LocalDate> {
        val response = client.get("https://nagerholidays.com/api/v4/Holidays/$countryCode/$year")
        check(response.status.isSuccess()) { "Nager Holidays HTTP ${response.status.value}" }
        return parseDates(response.bodyAsText())
    }

    @Serializable
    private data class HolidayResponse(val date: String)

    private val json = Json { ignoreUnknownKeys = true }

    internal fun parseDates(body: String): List<LocalDate> =
        json.decodeFromString<List<HolidayResponse>>(body).map { LocalDate.parse(it.date) }
}
