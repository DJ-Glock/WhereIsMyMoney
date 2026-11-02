package ru.glockapps.whereismymoney.screens.categories.child

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.glockapps.whereismymoney.model.enums.category.CategoryType
import ru.glockapps.whereismymoney.testing.DatabaseTest
import ru.glockapps.whereismymoney.R.string as AppText

class AddEditCategoryViewModelTest : DatabaseTest() {

    private lateinit var viewModel: AddEditCategoryViewModel

    private fun TestScope.createViewModel() {
        viewModel = AddEditCategoryViewModel(db)
        keepCollecting(viewModel.state)
    }

    private suspend fun allCategories() = db.categoryDao().selectAllCategories().first()

    private fun save() = viewModel.onEvent(AddEditCategoryEvent.SaveCategory { true })

    @Test
    fun `category without name is not saved`() = dbTest {
        createViewModel()

        save()
        advanceUntilIdle()

        assertEquals(AppText.expenses_category_name_empty, lastSnackbarResource())
        assertTrue(allCategories().isEmpty())
    }

    @Test
    fun `new category is stored with trimmed name, type and position`() = dbTest {
        createViewModel()
        viewModel.onEvent(AddEditCategoryEvent.SetName("  Salary "))
        viewModel.onEvent(AddEditCategoryEvent.SetCategoryType(CategoryType.INCOME))
        viewModel.onEvent(AddEditCategoryEvent.SetPosition(4))
        advanceUntilIdle()

        save()
        advanceUntilIdle()

        val category = allCategories().single()
        assertEquals("Salary", category.name)
        assertEquals(CategoryType.INCOME, category.type)
        assertEquals(4, category.position)
    }

    @Test
    fun `new child category is linked to its parent`() = dbTest {
        insertCategory(id = 10)
        createViewModel()
        viewModel.onEvent(AddEditCategoryEvent.SetName("Coffee"))
        viewModel.onEvent(AddEditCategoryEvent.SetParentCategory(10))
        advanceUntilIdle()

        save()
        advanceUntilIdle()

        assertEquals(10, allCategories().single { it.id != 10 }.parentCategoryId)
    }

    @Test
    fun `editing renames the category without creating a new one`() = dbTest {
        insertCategory(id = 10)
        createViewModel()
        viewModel.onEvent(AddEditCategoryEvent.SetEditingCategory(10))
        advanceUntilIdle()

        viewModel.onEvent(AddEditCategoryEvent.SetName("Groceries"))
        advanceUntilIdle()
        save()
        advanceUntilIdle()

        assertEquals("Groceries", allCategories().single().name)
    }

    @Test
    fun `double tap on save creates one category`() = dbTest {
        createViewModel()
        viewModel.onEvent(AddEditCategoryEvent.SetName("Food"))
        advanceUntilIdle()

        save()
        save()
        advanceUntilIdle()

        assertEquals(1, allCategories().size)
    }
}
