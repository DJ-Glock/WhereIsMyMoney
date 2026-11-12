package ru.glockapps.whereismymoney.model.database.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.MapColumn
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import ru.glockapps.whereismymoney.model.database.entities.Category
import ru.glockapps.whereismymoney.model.enums.category.CategoryType
import java.time.LocalDate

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

        BASE_CCY AS (SELECT DEFAULT_CURRENCY_CODE AS CODE FROM SETTINGS WHERE ID = 1),

        PARENT_CATEGORIES AS (
            SELECT ID, CASE WHEN SUM IS NULL THEN 0 ELSE SUM END AS SUM
            FROM
            (
                SELECT ID AS ID, SUM(CASE WHEN TYPE = 'REFUND' THEN -AMOUNT ELSE AMOUNT END) AS SUM
                FROM (
                    SELECT C.ID AS ID, T.TYPE AS TYPE,
                           CASE WHEN T.SOURCE_CURRENCY = (SELECT CODE FROM BASE_CCY)
                                THEN T.SOURCE_AMOUNT
                                ELSE T.SOURCE_AMOUNT * (SELECT RATE FROM FX_RATES WHERE BASE_CCY = T.SOURCE_CURRENCY AND TARGET_CCY = (SELECT CODE FROM BASE_CCY))  END AS AMOUNT
                    FROM CATEGORY C
                    INNER JOIN TRANSACTIONS T
                          ON C.ID = T.CATEGORY_ID
                          AND T.CREATION_DATE BETWEEN :dateFrom AND :dateTo
                          AND T.ACCOUNT_ID NOT IN (SELECT ID FROM ACCOUNT WHERE IS_HIDDEN = 1)
                          AND (:filterByAccounts = 0 OR T.ACCOUNT_ID IN (:accountIds))
                    WHERE 1=1
                      AND PARENT_CATEGORY_ID IS NULL
                      AND (C.ARCHIVED = 0 OR :includeArchived)
                )
                GROUP BY ID
            )
        ),

        CHILD_CATEGORIES AS (
            SELECT PARENT_CATEGORY_ID, CASE WHEN SUM IS NULL THEN 0 ELSE SUM END AS SUM
            FROM
            (
                SELECT PARENT_CATEGORY_ID, SUM(CASE WHEN TYPE = 'REFUND' THEN -AMOUNT ELSE AMOUNT END) AS SUM
                FROM (
                    SELECT C.PARENT_CATEGORY_ID AS PARENT_CATEGORY_ID, T.TYPE AS TYPE,
                       CASE WHEN T.SOURCE_CURRENCY = (SELECT CODE FROM BASE_CCY)
                            THEN T.SOURCE_AMOUNT
                            ELSE T.SOURCE_AMOUNT * (SELECT RATE FROM FX_RATES WHERE BASE_CCY = T.SOURCE_CURRENCY AND TARGET_CCY = (SELECT CODE FROM BASE_CCY))  END AS AMOUNT
                    FROM CATEGORY C
                    INNER JOIN TRANSACTIONS T
                          ON C.ID = T.CATEGORY_ID
                          AND T.CREATION_DATE BETWEEN :dateFrom AND :dateTo
                          AND T.ACCOUNT_ID NOT IN (SELECT ID FROM ACCOUNT WHERE IS_HIDDEN = 1)
                          AND (:filterByAccounts = 0 OR T.ACCOUNT_ID IN (:accountIds))
                    WHERE 1=1
                      AND PARENT_CATEGORY_ID IS NOT NULL
                      AND (C.ARCHIVED = 0 OR :includeArchived)
                )
                GROUP BY PARENT_CATEGORY_ID
            )
        ),
        ALL_CATEGORIES AS (
                        SELECT ID, CASE WHEN SUM IS NULL THEN 0 ELSE SUM END AS SUM
                        FROM
                        (
                        SELECT P.ID, SUM
                        FROM PARENT_CATEGORIES P
                        UNION ALL
                        SELECT C.PARENT_CATEGORY_ID, SUM
                        FROM CHILD_CATEGORIES C
                        )
        ),
        SUMMARY AS (
            SELECT ID, SUM(SUM)  AS SUM
            FROM ALL_CATEGORIES
            GROUP BY ID
        )

        SELECT C.*, CASE WHEN SUM IS NULL THEN 0 ELSE SUM END AS SUM
        FROM CATEGORY C
        LEFT JOIN SUMMARY S
        ON C.ID = S.ID
        WHERE 1=1
        AND PARENT_CATEGORY_ID IS NULL
        AND (C.ARCHIVED = 0 OR :includeArchived)
    """
    )
    fun selectParentCategoriesWithSummary(
        dateFrom: LocalDate,
        dateTo: LocalDate,
        includeArchived: Boolean,
        filterByAccounts: Boolean = false,
        accountIds: List<Int> = emptyList(),
    ): Flow<Map<Category, @MapColumn("SUM") Double>>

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
