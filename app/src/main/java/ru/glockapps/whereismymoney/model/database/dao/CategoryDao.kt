package ru.glockapps.whereismymoney.model.database.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import ru.glockapps.whereismymoney.model.database.entities.Category

@Dao
interface CategoryDao {
    @Query("SELECT * FROM CATEGORY")
    fun selectAllCategories(): Flow<List<Category>>

    @Query("SELECT * FROM CATEGORY WHERE ARCHIVED = 0 AND PARENT_CATEGORY_ID IS NULL")
    fun selectActiveParentCategories(): Flow<List<Category>>

    @Query("SELECT * FROM CATEGORY WHERE ARCHIVED = 1 AND PARENT_CATEGORY_ID IS NULL")
    fun selectArchivedParentCategories(): Flow<List<Category>>

    @Query("SELECT * FROM CATEGORY WHERE ARCHIVED = 0 AND PARENT_CATEGORY_ID = :id")
    fun selectActiveChildCategories(id: Int): Flow<List<Category>>

    @Query("SELECT * FROM CATEGORY WHERE ARCHIVED = 0 AND PARENT_CATEGORY_ID = :id")
    suspend fun selectActiveChildCategoriesOnce(id: Int): List<Category>

    @Query("SELECT * FROM CATEGORY WHERE ARCHIVED = 1 AND PARENT_CATEGORY_ID = :id")
    fun selectArchivedChildCategories(id: Int): Flow<List<Category>>

    @Query("SELECT * FROM CATEGORY WHERE ID = :id")
    suspend fun selectCategoryById(id: Int): Category

    @Query("SELECT * FROM CATEGORY WHERE ID = :id")
    fun selectCategoryByIdFlow(id: Int): Flow<Category>

    @Insert
    suspend fun insert(category: Category)

    @Update
    suspend fun update(category: Category)

    @Delete
    suspend fun delete(category: Category)
}
