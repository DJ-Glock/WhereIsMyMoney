package ru.glockapps.whereismymoney.model.database.converters

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import ru.glockapps.whereismymoney.model.enums.account.AccountType
import ru.glockapps.whereismymoney.model.enums.category.CategoryType
import ru.glockapps.whereismymoney.model.enums.settings.MainScreen
import ru.glockapps.whereismymoney.model.enums.settings.ScheduledViewMode
import ru.glockapps.whereismymoney.model.enums.transaction.HolidayStrategy
import ru.glockapps.whereismymoney.model.enums.transaction.IntervalType
import ru.glockapps.whereismymoney.model.enums.transaction.TransactionType
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Currency

class ConvertersTest {

    @Test
    fun `local date is stored as epoch day`() {
        val converter = LocalDateConverter()
        val date = LocalDate.of(2025, 7, 14)

        assertEquals(date.toEpochDay(), converter.fromLocalDate(date))
        assertEquals(date, converter.toLocalDate(converter.fromLocalDate(date)))
        assertNull(converter.fromLocalDate(null))
        assertNull(converter.toLocalDate(null))
    }

    @Test
    fun `local date time survives a round trip`() {
        val converter = LocalDateTimeConverter()
        val dateTime = LocalDateTime.of(2025, 7, 14, 10, 30, 15)

        assertEquals(dateTime, converter.toLocalDateTime(converter.fromLocalDateTime(dateTime)))
        assertNull(converter.fromLocalDateTime(null))
        assertNull(converter.toLocalDateTime(null))
    }

    @Test
    fun `currency is stored as its code`() {
        val converter = CurrencyConverter()

        assertEquals("USD", converter.fromCurrency(Currency.getInstance("USD")))
        assertEquals(Currency.getInstance("EUR"), converter.toCurrency("EUR"))
    }

    @Test
    fun `legacy debt account is read as current`() {
        assertEquals(AccountType.CURRENT, AccountTypeConverter().toAccountType("DEBT"))
    }

    @Test
    fun `enums are stored by name`() {
        TransactionType.entries.forEach {
            assertEquals(it, TransactionTypeConverter().run { toTransactionType(fromTransactionType(it)) })
        }
        CategoryType.entries.forEach {
            assertEquals(it, CategoryTypeConverter().run { toCategoryType(fromCategoryType(it)) })
        }
        AccountType.entries.forEach {
            assertEquals(it, AccountTypeConverter().run { toAccountType(fromAccountType(it)) })
        }
        IntervalType.entries.forEach {
            assertEquals(it, IntervalTypeConverter().run { toIntervalType(fromIntervalType(it)) })
        }
        HolidayStrategy.entries.forEach {
            assertEquals(it, HolidayStrategyConverter().run { toHolidayStrategy(fromHolidayStrategy(it)) })
        }
        MainScreen.entries.forEach {
            assertEquals(it, MainScreenConverter().run { toMainScreen(fromMainScreen(it)) })
        }
        ScheduledViewMode.entries.forEach {
            assertEquals(it, ScheduledViewModeConverter().run { toScheduledViewMode(fromScheduledViewMode(it)) })
        }
        // Stored values must not change: they are persisted in the database
        assertEquals("REFUND", TransactionTypeConverter().fromTransactionType(TransactionType.REFUND))
        assertEquals("ACCOUNTS", MainScreenConverter().fromMainScreen(MainScreen.ACCOUNTS))
        assertEquals("LIST", ScheduledViewModeConverter().fromScheduledViewMode(ScheduledViewMode.LIST))
    }
}
