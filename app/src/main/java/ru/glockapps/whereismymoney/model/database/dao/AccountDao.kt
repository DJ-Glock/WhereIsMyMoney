package ru.glockapps.whereismymoney.model.database.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import ru.glockapps.whereismymoney.common.ext.round
import ru.glockapps.whereismymoney.common.models.currency.PriceFormatter.BALANCE_DECIMAL_LENGTH
import ru.glockapps.whereismymoney.model.database.entities.Account
import ru.glockapps.whereismymoney.model.database.entities.AccountGroup
import java.math.BigDecimal

@Dao
interface AccountDao {
    @Transaction
    @Query(
        """
            SELECT * FROM ACCOUNT_GROUP AG
            JOIN ACCOUNT A ON A.GROUP_ID = AG.ID
            WHERE CLOSE_TIME IS NULL
        """
    )
    fun selectActiveAccountsWithGroups(): Flow<Map<AccountGroup, List<Account>>>

    @Transaction
    @Query("SELECT * FROM ACCOUNT A")
    fun selectAllAccounts(): Flow<List<Account>>

    @Query("SELECT DISTINCT COUNTRY_CODE FROM ACCOUNT WHERE COUNTRY_CODE IS NOT NULL")
    fun selectUsedCountryCodes(): Flow<List<String>>

    @Transaction
    @Query(
        """
            SELECT * FROM ACCOUNT A
            WHERE CLOSE_TIME IS NOT NULL
        """
    )
    fun selectArchivedAccounts(): Flow<List<Account>>

    @Query("SELECT * FROM ACCOUNT WHERE NAME LIKE '%' || :name || '%'")
    fun selectActiveAccountsWithGroupsWithNameLike(name: String): Flow<Account>

    @Query("SELECT * FROM ACCOUNT WHERE ID = :id")
    suspend fun selectAccountByIdOnce(id: Int): Account

    @Query("SELECT * FROM ACCOUNT WHERE ID = :id")
    fun selectAccountById(id: Int): Flow<Account?>

    @Query("SELECT * FROM ACCOUNT WHERE CLOSE_TIME IS NULL AND GROUP_ID = :groupId")
    suspend fun selectActiveAccountsByGroupIdOnce(groupId: Int): List<Account>

    @Query(
        """
            SELECT EXISTS(SELECT 1 FROM TRANSACTIONS WHERE ACCOUNT_ID = :id OR TARGET_ACCOUNT_ID = :id)
            OR EXISTS(SELECT 1 FROM SCHEDULED_TRANSACTIONS WHERE ACCOUNT_ID = :id OR TARGET_ACCOUNT_ID = :id)
        """
    )
    suspend fun hasOperations(id: Int): Boolean

    @Query("UPDATE ACCOUNT SET BALANCE = :balance WHERE ID = :id")
    suspend fun setBalance(id: Int, balance: BigDecimal)

    @Transaction
    suspend fun changeBalance(id: Int, delta: BigDecimal) {
        val balance = selectAccountByIdOnce(id).balance
        setBalance(id, (balance + delta).round(BALANCE_DECIMAL_LENGTH))
    }

    @Insert
    suspend fun insert(account: Account)

    @Update
    suspend fun update(account: Account)

    @Update
    suspend fun update(accounts: List<Account>)

    @Delete
    suspend fun delete(account: Account)
}
