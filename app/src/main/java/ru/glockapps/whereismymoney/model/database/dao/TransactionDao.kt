package ru.glockapps.whereismymoney.model.database.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import ru.glockapps.whereismymoney.model.database.entities.Transaction
import ru.glockapps.whereismymoney.model.enums.transaction.TransactionType
import java.math.BigDecimal
import java.time.LocalDate

@Dao
interface TransactionDao {
    // Period boundaries are inclusive; null boundary means no limit (null period = all time).
    // With filterByAccounts only transactions of accountIds are returned (transfers: either of the accounts).

    @Query(
        """
        SELECT * FROM TRANSACTIONS
        WHERE (:dateFrom IS NULL OR CREATION_DATE >= :dateFrom)
        AND (:dateTo IS NULL OR CREATION_DATE <= :dateTo)
        AND (:filterByAccounts = 0 OR ACCOUNT_ID IN (:accountIds) OR TARGET_ACCOUNT_ID IN (:accountIds))
    """,
    )
    fun selectTransactions(
        dateFrom: LocalDate?,
        dateTo: LocalDate?,
        filterByAccounts: Boolean = false,
        accountIds: List<Int> = emptyList(),
    ): Flow<List<Transaction>>

    @Query(
        """
        SELECT * FROM TRANSACTIONS
        WHERE (:dateFrom IS NULL OR CREATION_DATE >= :dateFrom)
        AND (:dateTo IS NULL OR CREATION_DATE <= :dateTo)
        AND (ACCOUNT_ID = :accountId OR TARGET_ACCOUNT_ID = :accountId)
    """,
    )
    fun selectAccountTransactions(accountId: Int, dateFrom: LocalDate?, dateTo: LocalDate?): Flow<List<Transaction>>

    @Query(
        """
        SELECT * FROM TRANSACTIONS
        WHERE (:dateFrom IS NULL OR CREATION_DATE >= :dateFrom)
        AND (:dateTo IS NULL OR CREATION_DATE <= :dateTo)
        AND CATEGORY_ID IN (
            SELECT ID FROM CATEGORY WHERE PARENT_CATEGORY_ID = :categoryId
            UNION
            SELECT :categoryId
        )
        AND (:filterByAccounts = 0 OR ACCOUNT_ID IN (:accountIds) OR TARGET_ACCOUNT_ID IN (:accountIds))
    """,
    )
    fun selectCategoryTransactions(
        categoryId: Int,
        dateFrom: LocalDate?,
        dateTo: LocalDate?,
        filterByAccounts: Boolean = false,
        accountIds: List<Int> = emptyList(),
    ): Flow<List<Transaction>>

    @Query(
        """
        SELECT T.* FROM TRANSACTIONS T
        LEFT JOIN CATEGORY C ON C.ID = T.CATEGORY_ID
        LEFT JOIN ACCOUNT A ON A.ID = T.ACCOUNT_ID
        LEFT JOIN ACCOUNT TA ON TA.ID = T.TARGET_ACCOUNT_ID
        WHERE (
            T.TARGET_AMOUNT LIKE :pattern ESCAPE '\'
            OR T.SOURCE_AMOUNT LIKE :pattern ESCAPE '\'
            OR LOWER(T.COMMENT) LIKE :pattern ESCAPE '\'
            OR LOWER(C.NAME) LIKE :pattern ESCAPE '\'
            OR LOWER(A.NAME) LIKE :pattern ESCAPE '\'
            OR LOWER(TA.NAME) LIKE :pattern ESCAPE '\'
        )
        AND (:accountId IS NULL OR T.ACCOUNT_ID = :accountId OR T.TARGET_ACCOUNT_ID = :accountId)
        AND (:categoryId IS NULL OR T.CATEGORY_ID IN (
            SELECT ID FROM CATEGORY WHERE PARENT_CATEGORY_ID = :categoryId
            UNION
            SELECT :categoryId
        ))
        AND (:dateFrom IS NULL OR T.CREATION_DATE >= :dateFrom)
        AND (:dateTo IS NULL OR T.CREATION_DATE <= :dateTo)
        AND (:filterByAccounts = 0 OR T.ACCOUNT_ID IN (:accountIds) OR T.TARGET_ACCOUNT_ID IN (:accountIds))
    """,
    )
    fun searchTransactions(
        pattern: String,
        accountId: Int?,
        categoryId: Int?,
        dateFrom: LocalDate? = null,
        dateTo: LocalDate? = null,
        filterByAccounts: Boolean = false,
        accountIds: List<Int> = emptyList(),
    ): Flow<List<Transaction>>

    @Query("SELECT * FROM TRANSACTIONS WHERE id = :id")
    fun selectTransactionById(id: Int): Flow<Transaction>

    @Query("SELECT * FROM TRANSACTIONS WHERE id = :id")
    suspend fun selectTransactionByIdOnce(id: Int): Transaction

    @Insert
    suspend fun insert(transaction: Transaction)

    @Update
    suspend fun update(transaction: Transaction)

    @Delete
    suspend fun delete(transaction: Transaction)
}

/**
 * Applies [transaction] to the account balances, [sign] = -1 reverts it.
 * Call inside a database transaction together with the change of the transaction itself.
 */
suspend fun AccountDao.applyToBalances(transaction: Transaction, sign: Int = 1) {
    val amount = transaction.sourceAmount * sign.toBigDecimal()
    when (transaction.type) {
        TransactionType.INCOME, TransactionType.REFUND, TransactionType.CORRECTION ->
            changeBalance(transaction.accountId, amount)

        TransactionType.EXPENSE -> changeBalance(transaction.accountId, -amount)

        TransactionType.TRANSFER -> {
            changeBalance(transaction.accountId, -amount)
            transaction.targetAccountId?.let {
                changeBalance(
                    it,
                    (transaction.targetAmount ?: BigDecimal.ZERO) * sign.toBigDecimal(),
                )
            }
        }
    }
}
