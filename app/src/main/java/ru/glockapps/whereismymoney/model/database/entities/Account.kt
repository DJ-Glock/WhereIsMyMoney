package ru.glockapps.whereismymoney.model.database.entities

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.fromColorLong
import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable
import ru.glockapps.whereismymoney.common.ext.isPositive
import ru.glockapps.whereismymoney.common.models.currency.PriceFormatter.DEFAULT_CURRENCY
import ru.glockapps.whereismymoney.model.defaults.AccountIcons.DEFAULT_ACCOUNT_ICON_NAME
import ru.glockapps.whereismymoney.model.enums.account.AccountType
import ru.glockapps.whereismymoney.model.serializers.CurrencyAsStringSerializer
import java.math.BigDecimal
import java.time.LocalDateTime
import java.util.Currency

@Entity(
    tableName = "ACCOUNT",
    foreignKeys = [
        ForeignKey(
            entity = AccountGroup::class,
            parentColumns = arrayOf("ID"),
            childColumns = arrayOf("GROUP_ID"),
            onDelete = ForeignKey.SET_DEFAULT,
        ),
    ],
    indices = [Index("GROUP_ID")]
)
data class Account(
    @PrimaryKey(true) @ColumnInfo("ID") val id: Int = 0,
    @ColumnInfo("NAME") val name: String = "",
    @ColumnInfo("CURRENCY")
    @Serializable(CurrencyAsStringSerializer::class) val currency: Currency = DEFAULT_CURRENCY,
    @ColumnInfo("TYPE") val type: AccountType = AccountType.CURRENT,
    @ColumnInfo("INITIAL_BALANCE") val initialBalance: BigDecimal = BigDecimal.ZERO,
    @ColumnInfo("BALANCE") val balance: BigDecimal = initialBalance,
    @ColumnInfo("CREDIT_LIMIT") val creditLimit: BigDecimal = BigDecimal.ZERO,
    @ColumnInfo("OPEN_TIME") val openTime: LocalDateTime = LocalDateTime.now(),
    @ColumnInfo("CLOSE_TIME") val closeTime: LocalDateTime? = null,
    @ColumnInfo("IS_HIDDEN") val hidden: Boolean = false,
    @ColumnInfo("GROUP_ID", defaultValue = "0") val groupId: Int = 0,
    @ColumnInfo("POSITION") val position: Int = 0,
    @ColumnInfo("ICON_NAME") val iconName: String = DEFAULT_ACCOUNT_ICON_NAME,
    @ColumnInfo("COLOR") val colorLong: Long = 0,
    @ColumnInfo("COUNTRY_CODE") val countryCode: String? = null,
) {
    val creditLeft: BigDecimal
        get() {
            if (balance < -creditLimit) return BigDecimal.ZERO
            if (balance.isPositive()) return creditLimit
            return (creditLimit + balance).abs()
        }

    val archived: Boolean
        get() = closeTime != null

    val color: Color
        get() = Color.fromColorLong(colorLong)
}

/** Accounts in the order of the accounts screen: by group position, then by position in the group */
fun Map<AccountGroup, List<Account>>.sortedAccounts(): List<Account> =
    entries.sortedBy { it.key.position }.flatMap { (_, accounts) -> accounts.sortedBy { it.position } }

fun List<Account>.sumUpBalance(baseCurrency: Currency, fxRates: List<FxRate>): BigDecimal =
    this.filterNot { it.hidden }.sumOf { account ->
        when {
            account.currency == baseCurrency -> account.balance
            else -> {
                val fxRate = fxRates.filter { it.baseCcy == account.currency }
                    .firstOrNull { it.targetCcy == baseCurrency } ?: FxRate()
                val calculatedBalance = account.balance * fxRate.rate
                calculatedBalance
            }
        }
    }
