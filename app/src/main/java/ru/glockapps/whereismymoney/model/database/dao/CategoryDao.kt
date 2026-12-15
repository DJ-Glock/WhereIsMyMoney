package ru.glockapps.whereismymoney.model.database.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import ru.glockapps.whereismymoney.model.database.entities.Category
import ru.glockapps.whereismymoney.model.enums.category.CategoryType
import java.math.BigDecimal
import java.time.LocalDate

data class CategoryContribution(
    @Embedded val category: Category,
    val amount: BigDecimal?,
    val conversion: BigDecimal?,
    val refund: Boolean,
)

@Dao
interface CategoryDao {
    @Query("SELECT * FROM CATEGORY")
    fun selectAllCategories(): Flow<List<Category>>

    @Query(
        """
        WITH LATEST_RATES AS (SELECT BASE_CCY, TARGET_CCY, MAX(DATE) AS DATE FROM FX_RATE GROUP BY BASE_CCY, TARGET_CCY),
        FX_RATES AS (
            SELECT BASE_CCY, TARGET_CCY, RATE FROM FX_RATE_OVERRIDE
            UNION ALL
            SELECT R.BASE_CCY, R.TARGET_CCY, R.RATE
            FROM FX_RATE R
            INNER JOIN LATEST_RATES L ON R.BASE_CCY = L.BASE_CCY AND R.TARGET_CCY = L.TARGET_CCY AND R.DATE = L.DATE
            WHERE NOT EXISTS (
                SELECT 1 FROM FX_RATE_OVERRIDE O WHERE O.BASE_CCY = R.BASE_CCY AND O.TARGET_CCY = R.TARGET_CCY
            )
        ),

        CONTRIBUTIONS AS (
            SELECT COALESCE(C.PARENT_CATEGORY_ID, C.ID) AS PARENT_ID,
                   T.SOURCE_AMOUNT AS amount, T.TYPE = 'REFUND' AS refund,
                   CASE WHEN T.SOURCE_CURRENCY = S.DEFAULT_CURRENCY_CODE THEN '1'
                        ELSE R.RATE END AS conversion
            FROM TRANSACTIONS T
            JOIN CATEGORY C ON C.ID = T.CATEGORY_ID
            JOIN ACCOUNT A ON A.ID = T.ACCOUNT_ID AND A.IS_HIDDEN = 0
            JOIN SETTINGS S ON S.ID = 1
            LEFT JOIN FX_RATES R ON R.BASE_CCY = T.SOURCE_CURRENCY AND R.TARGET_CCY = S.DEFAULT_CURRENCY_CODE
            WHERE T.CREATION_DATE BETWEEN :dateFrom AND :dateTo
              AND (:filterByAccounts = 0 OR T.ACCOUNT_ID IN (:accountIds))
              AND (C.ARCHIVED = 0 OR :includeArchived)
        )
        SELECT C.*, T.amount, T.conversion, COALESCE(T.refund, 0) AS refund
        FROM CATEGORY C LEFT JOIN CONTRIBUTIONS T ON C.ID = T.PARENT_ID
        WHERE C.PARENT_CATEGORY_ID IS NULL AND (C.ARCHIVED = 0 OR :includeArchived)
        """
    )
    fun selectContributions(
        dateFrom: LocalDate,
        dateTo: LocalDate,
        includeArchived: Boolean,
        filterByAccounts: Boolean,
        accountIds: List<Int>,
    ): Flow<List<CategoryContribution>>

    // SQLite SUM and multiplication coerce decimal text to floating point.
    fun selectParentCategoriesWithSummary(
        dateFrom: LocalDate,
        dateTo: LocalDate,
        includeArchived: Boolean,
        filterByAccounts: Boolean = false,
        accountIds: List<Int> = emptyList(),
    ): Flow<Map<Category, BigDecimal>> =
        selectContributions(dateFrom, dateTo, includeArchived, filterByAccounts, accountIds)
            .map { rows ->
                rows.groupingBy { it.category }.fold(BigDecimal.ZERO) { total, row ->
                    // Keep empty categories and skip foreign amounts without an applicable rate.
                    if (row.amount == null || row.conversion == null) return@fold total
                    val value = row.amount * row.conversion
                    if (row.refund) total - value else total + value
                }
            }

    @Query("SELECT * FROM CATEGORY WHERE ARCHIVED = 0 AND PARENT_CATEGORY_ID IS NULL")
    fun selectActiveParentCategories(): Flow<List<Category>>

    @Query("SELECT * FROM CATEGORY WHERE TYPE = :type AND ARCHIVED = 0 AND PARENT_CATEGORY_ID IS NULL")
    suspend fun selectActiveParentCategoriesOnce(type: CategoryType): List<Category>

    @Query("SELECT * FROM CATEGORY WHERE ARCHIVED = 1 AND PARENT_CATEGORY_ID IS NULL")
    fun selectArchivedParentCategories(): Flow<List<Category>>

    @Query("SELECT * FROM CATEGORY WHERE TYPE = :type AND ARCHIVED = 1 AND PARENT_CATEGORY_ID IS NULL")
    suspend fun selectArchivedParentCategoriesOnce(type: CategoryType): List<Category>

    @Query("SELECT * FROM CATEGORY WHERE ARCHIVED = 0 AND PARENT_CATEGORY_ID = :id")
    fun selectActiveChildCategories(id: Int): Flow<List<Category>>

    @Query("SELECT * FROM CATEGORY WHERE ARCHIVED = 0 AND PARENT_CATEGORY_ID = :id")
    suspend fun selectActiveChildCategoriesOnce(id: Int): List<Category>

    @Query("SELECT * FROM CATEGORY WHERE ARCHIVED = 1 AND PARENT_CATEGORY_ID = :id")
    fun selectArchivedChildCategories(id: Int): Flow<List<Category>>

    @Query("SELECT * FROM CATEGORY WHERE ARCHIVED = 1 AND PARENT_CATEGORY_ID = :id")
    suspend fun selectArchivedChildCategoriesOnce(id: Int): List<Category>

    @Query("SELECT * FROM CATEGORY WHERE ID = :id")
    suspend fun selectCategoryByIdOnce(id: Int): Category

    @Query("SELECT * FROM CATEGORY WHERE ID = :id")
    fun selectCategoryById(id: Int): Flow<Category>

    @Query("SELECT * FROM CATEGORY WHERE ID = (SELECT CASE WHEN PARENT_CATEGORY_ID IS NULL THEN ID ELSE PARENT_CATEGORY_ID END AS ID FROM CATEGORY WHERE ID = :id)")
    suspend fun selectParentCategoryOrSelfByIdOnce(id: Int): Category

    @Insert
    suspend fun insert(category: Category)

    @Update
    suspend fun update(category: Category)

    @Update
    suspend fun update(categories: List<Category>)

    @Delete
    suspend fun delete(category: Category)

    @Query("DELETE FROM CATEGORY WHERE PARENT_CATEGORY_ID = :parentCategoryId")
    suspend fun deleteChildCategories(parentCategoryId: Int)
}
