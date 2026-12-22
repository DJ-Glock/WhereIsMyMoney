package ru.glockapps.whereismymoney.model.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import ru.glockapps.whereismymoney.model.database.entities.ActiveBankChannel
import ru.glockapps.whereismymoney.model.database.entities.BankChannel
import ru.glockapps.whereismymoney.model.database.entities.BankNotification
import ru.glockapps.whereismymoney.model.database.entities.NotificationImportSettings
import ru.glockapps.whereismymoney.model.enums.transaction.TransactionType
import ru.glockapps.whereismymoney.model.notifications.BankNotificationParser
import ru.glockapps.whereismymoney.model.notifications.normalizedNotificationText

private const val ORDERED_CHANNELS = "SELECT * FROM NOTIFICATION_CHANNEL ORDER BY PRIORITY, ID"
private const val AVAILABLE_CHANNELS = """
    SELECT C.*, A.CURRENCY, T.CURRENCY AS TARGET_CURRENCY
    FROM NOTIFICATION_CHANNEL C JOIN ACCOUNT A ON A.ID = C.ACCOUNT_ID
    LEFT JOIN ACCOUNT T ON T.ID = C.TARGET_ACCOUNT_ID
    WHERE A.CLOSE_TIME IS NULL AND (
        (C.TYPE != 'TRANSFER' AND C.TARGET_ACCOUNT_ID IS NULL) OR
        (C.TYPE = 'TRANSFER' AND T.ID != A.ID AND T.CLOSE_TIME IS NULL)
    )
"""
private const val CHANNEL_ORDER = " ORDER BY C.PRIORITY, C.ID"

@Dao
interface BankNotificationDao {
    @Query("SELECT * FROM NOTIFICATION_IMPORT WHERE ID = 1")
    fun observeImport(): Flow<NotificationImportSettings?>

    @Query("SELECT * FROM NOTIFICATION_IMPORT WHERE ID = 1")
    suspend fun importSettings(): NotificationImportSettings?

    @Upsert
    suspend fun setImport(settings: NotificationImportSettings)

    @Transaction
    suspend fun setNotificationsEnabled(enabled: Boolean) =
        setImport(importSettings()?.copy(enabled = enabled) ?: NotificationImportSettings(enabled = enabled))

    @Transaction
    suspend fun setSmsEnabled(enabled: Boolean) =
        setImport(importSettings()?.copy(smsEnabled = enabled) ?: NotificationImportSettings(enabled = false, smsEnabled = enabled))

    @Query(ORDERED_CHANNELS)
    fun observeChannels(): Flow<List<BankChannel>>

    @Query(ORDERED_CHANNELS)
    suspend fun channels(): List<BankChannel>

    /** Manual input uses the same accounts and priority without enabling either automatic source. */
    @Query(AVAILABLE_CHANNELS + CHANNEL_ORDER)
    suspend fun availableChannels(): List<ActiveBankChannel>

    @Query(
        AVAILABLE_CHANNELS + """
        AND EXISTS (
            SELECT 1 FROM NOTIFICATION_IMPORT WHERE ID = 1 AND CASE WHEN :sms THEN SMS_ENABLED ELSE ENABLED END = 1
        )
        """ + CHANNEL_ORDER,
    )
    suspend fun activeChannels(sms: Boolean = false): List<ActiveBankChannel>

    @Query("SELECT EXISTS(SELECT 1 FROM ACCOUNT WHERE ID = :accountId AND CLOSE_TIME IS NULL)")
    suspend fun hasActiveAccount(accountId: Int): Boolean

    @Insert
    suspend fun insertChannel(channel: BankChannel)

    @Update
    suspend fun updateChannels(channels: List<BankChannel>)

    @Query("DELETE FROM NOTIFICATION_CHANNEL WHERE ID = :id")
    suspend fun deleteChannel(id: Int)

    @Transaction
    suspend fun saveChannel(input: BankChannel): Boolean {
        val targetId = if (input.type == TransactionType.TRANSFER) {
            val id = input.targetAccountId ?: return false
            if (id == input.accountId || !hasActiveAccount(id)) return false
            id
        } else null
        val channel = input.copy(
            name = input.name.trim(),
            pattern = input.pattern.normalizedNotificationText(),
            targetAccountId = targetId,
        )
        if (channel.name.isBlank() || channel.type !in BankNotificationParser.types ||
            !BankNotificationParser.validPattern(channel.pattern) || !hasActiveAccount(channel.accountId)
        ) return false
        val rows = channels()
        if (rows.any { it.id != channel.id && it.name.equals(channel.name, ignoreCase = true) }) return false
        if (channel.id == 0) {
            insertChannel(channel.copy(priority = (rows.lastOrNull()?.priority ?: 0L) + 1))
        } else {
            val old = rows.firstOrNull { it.id == channel.id } ?: return false
            updateChannels(listOf(channel.copy(priority = old.priority)))
        }
        return true
    }

    @Transaction
    suspend fun moveChannel(id: Int, up: Boolean) {
        val rows = channels()
        val index = rows.indexOfFirst { it.id == id }
        val row = rows.getOrNull(index) ?: return
        val other = rows.getOrNull(if (up) index - 1 else index + 1) ?: return
        updateChannels(listOf(row.copy(priority = other.priority), other.copy(priority = row.priority)))
    }

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(notification: BankNotification): Long

    @Upsert
    suspend fun upsert(notification: BankNotification)

    @Query("SELECT * FROM BANK_NOTIFICATION WHERE ID = :id")
    suspend fun byId(id: String): BankNotification?

    @Query("DELETE FROM BANK_NOTIFICATION WHERE ID = :id")
    suspend fun forget(id: String)

    @Query(
        """
        SELECT * FROM BANK_NOTIFICATION
        WHERE ACCOUNT_ID IS NOT NULL
        ORDER BY POSTED_AT DESC, ID
        """,
    )
    fun pending(): Flow<List<BankNotification>>

    @Query("SELECT * FROM BANK_NOTIFICATION WHERE ID = :id AND ACCOUNT_ID IS NOT NULL")
    suspend fun pendingById(id: String): BankNotification?

    @Query(
        """
        SELECT N.* FROM BANK_NOTIFICATION N JOIN ACCOUNT A ON A.ID = N.ACCOUNT_ID
        LEFT JOIN ACCOUNT T ON T.ID = N.TARGET_ACCOUNT_ID
        WHERE N.ID = :id AND A.CLOSE_TIME IS NULL AND A.CURRENCY = N.CURRENCY
        AND (N.TYPE != 'TRANSFER' OR (T.ID != A.ID AND T.CLOSE_TIME IS NULL AND T.CURRENCY = N.TARGET_CURRENCY))
        """,
    )
    suspend fun reviewableById(id: String): BankNotification?

    @Update
    suspend fun update(notification: BankNotification)

    @Query(
        """
        DELETE FROM BANK_NOTIFICATION WHERE ID IN (
            SELECT ID FROM BANK_NOTIFICATION WHERE ACCOUNT_ID IS NULL
            ORDER BY POSTED_AT DESC, ID LIMIT -1 OFFSET 1024
        )
        """,
    )
    suspend fun pruneReceipts()

    /** Called on dismissal or within the same transaction as the balance update. */
    @Transaction
    suspend fun finish(id: String): Boolean {
        val notification = pendingById(id) ?: return false
        update(notification.copy(draft = null))
        pruneReceipts()
        return true
    }
}
