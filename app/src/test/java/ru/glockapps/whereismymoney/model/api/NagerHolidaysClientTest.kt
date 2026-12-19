package ru.glockapps.whereismymoney.model.api

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.format.DateTimeParseException

class NagerHolidaysClientTest {
    @Test
    fun `only the ISO date is read from each v4 entry`() {
        val body = """
            [
                {"date":"2027-01-01","nationalHoliday":false,"holidayTypes":["Bank"],"subdivisionCodes":null},
                {"date":"2027-04-02","name":"Example","countryCode":"DE"}
            ]
        """.trimIndent()
        val dates = NagerHolidaysClient().parseDates(body)
        assertEquals(listOf(LocalDate.of(2027, 1, 1), LocalDate.of(2027, 4, 2)), dates)
    }

    @Test(expected = DateTimeParseException::class)
    fun `invalid dates reject the response instead of importing a partial list`() {
        NagerHolidaysClient().parseDates("""[{"date":"2027-01-01"},{"date":"2027-02-29"}]""")
    }
}
