package ru.glockapps.whereismymoney.model.database.dao

import androidx.room.RoomDatabase
import androidx.room.withTransaction
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.glockapps.whereismymoney.model.database.entities.Holiday
import ru.glockapps.whereismymoney.model.database.entities.ScheduledTransaction
import ru.glockapps.whereismymoney.model.enums.transaction.HolidayStrategy
import ru.glockapps.whereismymoney.testing.DatabaseTest
import java.math.BigDecimal
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class ScheduledTransactionDaoTest : DatabaseTest() {
    private val dao get() = db.scheduledTransactionDao()
    private val friday = LocalDate.of(2027, 7, 30)
    private val saturday = friday.plusDays(1)
    private val monday = friday.plusDays(3)
    private val payment = ScheduledTransaction(
        id = 1,
        accountId = 1,
        plannedNextDate = friday,
        holidayStrategy = HolidayStrategy.NEXT_WORKING_DAY,
    )
    private val queries = mutableListOf<String>()
    override val queryCallback = RoomDatabase.QueryCallback { sql, _ -> queries.add(sql.trim()) }

    private suspend fun account(id: Int, code: String) {
        db.accountDao().update(insertAccount(id).copy(countryCode = code))
    }

    @Test
    fun `first payment and account switch never emit a date from a missing calendar`() = dbTest {
        account(1, "DE")
        account(2, "FR")
        db.holidayDao().insert(Holiday("DE", friday))
        db.holidayDao().insert(Holiday("FR", friday))
        db.holidayDao().insert(Holiday("FR", saturday, isHoliday = false))
        val dates = mutableListOf<LocalDate?>()
        val due = mutableListOf<Boolean>()
        backgroundScope.launch {
            dao.observeSchedule().map { it.transactions.singleOrNull()?.realNextDate }.toList(dates)
        }
        backgroundScope.launch { dao.scheduledTransactionsDueByDateExist(friday).toList(due) }
        runCurrent()

        dao.insert(payment)
        runCurrent()
        dao.update(payment.copy(accountId = 2))
        runCurrent()
        db.withTransaction {
            db.holidayDao().delete(Holiday("DE", friday))
            dao.update(payment.copy(plannedNextDate = monday))
        }
        runCurrent()

        assertEquals(listOf(null, monday, saturday, monday), dates)
        assertEquals(listOf(false), due)
    }

    @Test
    fun `accounts in one country share a calendar and balance changes do not reload it`() = dbTest {
        account(1, "DE")
        account(2, "DE")
        db.holidayDao().insert(Holiday("DE", friday))
        dao.insert(payment)
        dao.insert(payment.copy(id = 2, accountId = 2))
        val schedule = dao.observeSchedule().first()
        assertEquals(listOf(monday, monday), schedule.transactions.map { it.realNextDate })
        assertSame(schedule.holidaysByAccount.getValue(1), schedule.holidaysByAccount.getValue(2))

        keepCollecting(dao.observeSchedule())
        keepCollecting(dao.scheduledTransactionsDueByDateExist(friday))
        runCurrent()
        assertTrue(queries.any { it.contains("FROM HOLIDAY_CALENDAR") })
        queries.clear()
        db.accountDao().setBalance(1, BigDecimal.TEN)
        runCurrent()
        assertFalse(queries.any { it.contains("FROM HOLIDAY_CALENDAR") })
        assertFalse(queries.any { it.startsWith("SELECT * FROM SCHEDULED_TRANSACTIONS") })
    }

    @Test
    fun `indicator observes a holiday edit without reading full transactions`() = dbTest {
        account(1, "DE")
        dao.insert(payment)
        dao.insert(payment.copy(id = 2, plannedNextDate = monday))
        val due = mutableListOf<Boolean>()
        runCurrent()
        queries.clear()
        backgroundScope.launch { dao.scheduledTransactionsDueByDateExist(friday).toList(due) }
        runCurrent()
        val holiday = Holiday("DE", friday)
        db.holidayDao().insert(holiday)
        runCurrent()
        db.holidayDao().delete(holiday)
        runCurrent()

        assertEquals(listOf(true, false, true), due)
        assertTrue(queries.any { it.contains("FROM HOLIDAY_CALENDAR") })
        assertFalse(queries.any { it.startsWith("SELECT * FROM SCHEDULED_TRANSACTIONS") })
    }

    @Test
    fun `indicator tracks the earliest effective date across countries and strategies`() = dbTest {
        account(1, "DE")
        insertAccount(id = 2)
        db.holidayDao().insert(Holiday("DE", friday))
        db.holidayDao().insert(Holiday("DE", monday))
        db.holidayDao().insert(Holiday("FR", saturday, isHoliday = false))
        val due = mutableListOf<Boolean>()
        backgroundScope.launch { dao.scheduledTransactionsDueByDateExist(saturday).toList(due) }
        runCurrent()

        dao.insert(payment)
        dao.insert(payment.copy(id = 2, accountId = 2, plannedNextDate = saturday))
        runCurrent()
        assertEquals(listOf(false), due)

        val source = db.accountDao().selectAccountByIdOnce(2)
        db.accountDao().update(source.copy(countryCode = "FR"))
        runCurrent()
        db.accountDao().update(source.copy(countryCode = "DE"))
        runCurrent()
        assertEquals(listOf(false, true, false), due)

        queries.clear()
        dao.insert(payment.copy(id = 3, holidayStrategy = HolidayStrategy.SAME_DAY))
        runCurrent()
        assertEquals(listOf(false, true, false, true), due)
        assertFalse(queries.any { it.contains("FROM HOLIDAY_CALENDAR") })
    }

    @Test
    fun `indicator includes a future date moved back across a holiday and a weekend`() = dbTest {
        account(1, "DE")
        db.holidayDao().insert(Holiday("DE", monday))
        dao.insert(payment.copy(plannedNextDate = monday, holidayStrategy = HolidayStrategy.PREVIOUS_WORKING_DAY))
        assertTrue(dao.scheduledTransactionsDueByDateExist(friday).first())
        db.holidayDao().insert(Holiday("DE", saturday, isHoliday = false))
        assertFalse(dao.scheduledTransactionsDueByDateExist(friday).first())
        assertTrue(dao.scheduledTransactionsDueByDateExist(saturday).first())
    }
}
