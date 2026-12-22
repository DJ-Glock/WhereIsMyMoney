package ru.glockapps.whereismymoney.model.notifications

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceUntilIdle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.glockapps.whereismymoney.model.database.entities.NotificationRule
import ru.glockapps.whereismymoney.model.enums.category.CategoryType
import ru.glockapps.whereismymoney.screens.settings.notifications.NotificationRuleEvent
import ru.glockapps.whereismymoney.screens.settings.notifications.NotificationRulesViewModel
import ru.glockapps.whereismymoney.testing.DatabaseTest

@OptIn(ExperimentalCoroutinesApi::class)
class NotificationRulesTest : DatabaseTest() {
    private val dao get() = db.notificationRuleDao()

    @Test
    fun `literal phrases ignore case and outer spaces including non ASCII letters`() = dbTest {
        insertCategory(10)
        assertFalse(dao.save(null, "   ", 10, null))
        assertTrue(dao.save(null, "  Кафе *[МИР].  ", 10, null))
        assertEquals("Кафе *[МИР].", dao.observeRules().first().single().pattern)
        assertEquals(10, dao.match("Оплата в КАФЕ *[мир]. сегодня")?.categoryId)
        assertNull(dao.match("Кафе Мир"))
        assertNull(dao.match("Кафе *[МИР]"))
        assertNull(dao.match(""))
    }

    @Test
    fun `pipe separates literal alternatives without empty matches or regex expansion`() = dbTest {
        insertCategory(10)
        insertCategory(11, parentCategoryId = 10)
        insertCategory(20)
        assertFalse(dao.save(null, " |  ||\u200B", 10, null))
        assertTrue(dao.save(null, " | rewe | EDEKA ||kaUfland| PAY.MTS.RU | АЗС   №1 |", 10, 11))
        for (shop in listOf("Rewe", "edeka", "KAUFLAND", "pay.mts.ru", "азс\u00A0№1")) {
            assertEquals(11, dao.match("Paid at $shop yesterday")?.subcategoryId)
        }
        assertNull(dao.match("PAYxMTSxRU"))
        assertNull(dao.match("Other store"))
        assertTrue(dao.save(null, "edeka|other", 20, null))
        assertEquals(10, dao.match("Edeka")?.categoryId)
        dao.move(dao.observeRules().first().last().id, up = true)
        assertEquals(20, dao.match("Edeka")?.categoryId)
    }

    @Test
    fun `first match follows saved order and editing keeps a rules position`() = dbTest {
        insertCategory(10)
        insertCategory(20)
        insertCategory(21, parentCategoryId = 20)
        val vm = NotificationRulesViewModel(db)
        keepCollecting(vm.state)
        val generic = NotificationRule(pattern = "paypal", categoryId = 10)
        vm.onEvent(NotificationRuleEvent.Save(generic))
        advanceUntilIdle()
        vm.onEvent(NotificationRuleEvent.Save(NotificationRule(pattern = "PayPal *Ebay", categoryId = 20, subcategoryId = 21)))
        advanceUntilIdle()
        val message = "Your refund of €1.00 from PAYPAL *EBAY DE has been successfully processed."
        val (first, second) = vm.state.value.rules
        assertEquals(first, dao.match(message))
        vm.onEvent(NotificationRuleEvent.Move(first.id, up = true))
        vm.onEvent(NotificationRuleEvent.Move(second.id, up = false))
        advanceUntilIdle()
        assertEquals(listOf(first, second), vm.state.value.rules)
        vm.onEvent(NotificationRuleEvent.Move(second.id, up = true))
        advanceUntilIdle()
        assertEquals(21, dao.match(message)?.subcategoryId)
        vm.onEvent(NotificationRuleEvent.Edit(second))
        advanceUntilIdle()
        vm.onEvent(NotificationRuleEvent.Save(second.copy(pattern = "EBAY DE", subcategoryId = null)))
        advanceUntilIdle()
        assertNull(vm.state.value.editing)
        assertEquals(second.id, dao.match(message)?.id)
        assertNull(dao.match(message)?.subcategoryId)
        vm.onEvent(NotificationRuleEvent.Move(second.id, up = false))
        advanceUntilIdle()
        assertEquals(first.id, dao.match(message)?.id)
        vm.onEvent(NotificationRuleEvent.Delete(first.id))
        advanceUntilIdle()
        assertEquals(second.id, dao.match(message)?.id)
        assertEquals(listOf(second.id), dao.observeRules().first().map { it.id })
    }

    @Test
    fun `only active expense parents and their own active children are valid`() = dbTest {
        val parent = insertCategory(10)
        val child = insertCategory(11, parentCategoryId = 10)
        insertCategory(20)
        insertCategory(30, type = CategoryType.INCOME)
        assertFalse(dao.save(null, "Shop", 30, null))
        assertFalse(dao.save(null, "Shop", 11, null))
        assertFalse(dao.save(null, "Shop", 20, 11))
        assertFalse(dao.save(null, "Shop", 10, 10))
        assertTrue(dao.save(null, "Shop", 10, 11))
        assertTrue(dao.save(null, "Shop", 20, null))
        db.categoryDao().update(child.copy(archived = true))
        assertFalse(dao.save(null, "Cafe", 10, 11))
        assertEquals(20, dao.match("Shop")?.categoryId)
        db.categoryDao().update(child.copy(parentCategoryId = 20))
        assertEquals(20, dao.match("Shop")?.categoryId)
        db.categoryDao().update(child)
        assertEquals(11, dao.match("Shop")?.subcategoryId)
        db.categoryDao().update(parent.copy(archived = true))
        assertEquals(20, dao.match("Shop")?.categoryId)
        assertFalse(dao.save(null, "Cafe", 10, null))
        db.categoryDao().delete(child)
        assertEquals(20, dao.observeRules().first().single().categoryId)
        db.categoryDao().delete(db.categoryDao().selectCategoryByIdOnce(20))
        assertTrue(dao.observeRules().first().isEmpty())
    }
}
