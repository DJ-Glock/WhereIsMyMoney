package ru.glockapps.whereismymoney.screens.scheduled

import ru.glockapps.whereismymoney.common.ext.getNextDateType
import ru.glockapps.whereismymoney.common.models.currency.PriceFormatter
import ru.glockapps.whereismymoney.model.database.entities.Account
import ru.glockapps.whereismymoney.model.database.entities.Category
import ru.glockapps.whereismymoney.model.database.entities.FxRate
import ru.glockapps.whereismymoney.model.database.entities.ScheduledTransaction
import ru.glockapps.whereismymoney.model.database.entities.Settings
import ru.glockapps.whereismymoney.model.enums.scheduled.NextDateType
import ru.glockapps.whereismymoney.model.enums.settings.ScheduledViewMode
import ru.glockapps.whereismymoney.model.enums.transaction.TransactionType
import java.time.LocalDate
import java.time.YearMonth
import java.util.Currency

data class ScheduledState(
    val transactions: List<ScheduledTransaction> = emptyList(),
    val accounts: List<Account> = emptyList(),
    val categories: List<Category> = emptyList(),
    val fxRates: List<FxRate> = emptyList(),
    val settings: Settings = Settings(1, false, PriceFormatter.DEFAULT_CURRENCY),

    val selectedTransaction: ScheduledTransaction? = null,
    val showingContextMenu: Boolean = false,
    val removingTransaction: Boolean = false,

    /** Refreshed every time the screen is shown, the app can be resumed on another day */
    val today: LocalDate = LocalDate.now(),
    /** Month shown in the calendar mode, not earlier than the current one */
    val calendarMonth: YearMonth = YearMonth.from(today),
    val calendar: ScheduledMonth = ScheduledMonth(calendarMonth),
) {
    val viewMode: ScheduledViewMode
        get() = settings.scheduledViewMode

    val canShowPreviousMonth: Boolean
        get() = calendarMonth > YearMonth.from(today)

    val transactionsGrouped: Map<NextDateType, List<ScheduledTransaction>>
        get() = transactions.sortedBy { it.realNextDate }.groupBy { it.realNextDate.getNextDateType() }

    fun getAccount(id: Int): Account =
        accounts.firstOrNull { it.id == id } ?: Account()

    fun getCategory(id: Int): Category =
        categories.firstOrNull { it.id == id } ?: Category()

    /** Net sum of incomes/refunds minus expenses in the default currency. Transfers are ignored */
    fun sumUp(transactions: List<ScheduledTransaction>): Double =
        transactions.sumOf { signedAmount(it) ?: 0.0 }

    /** Amount in the default currency: positive for incomes/refunds, negative for expenses, null for transfers */
    fun signedAmount(transaction: ScheduledTransaction): Double? {
        val amount = toDefaultCurrency(transaction.sourceAmount, transaction.sourceCurrency)
        return when (transaction.type) {
            TransactionType.INCOME, TransactionType.REFUND -> amount
            TransactionType.EXPENSE -> -amount
            else -> null
        }
    }

    /** [signedAmount] of an income or expense of a visible account, null otherwise */
    fun visibleSignedAmount(transaction: ScheduledTransaction, visibleAccountIds: Set<Int>): Double? =
        signedAmount(transaction)?.takeIf { transaction.accountId in visibleAccountIds }

    /**
     * How the transaction changes the total balance of visible accounts, in the default currency.
     * A transfer counts only for its visible side: e.g. a transfer to a hidden account lowers the balance.
     */
    fun visibleBalanceChange(transaction: ScheduledTransaction, visibleAccountIds: Set<Int>): Double {
        if (transaction.type != TransactionType.TRANSFER) {
            return visibleSignedAmount(transaction, visibleAccountIds) ?: 0.0
        }

        val outgoing = when (transaction.accountId in visibleAccountIds) {
            true -> toDefaultCurrency(transaction.sourceAmount, transaction.sourceCurrency)
            false -> 0.0
        }
        val incoming = when (transaction.targetAccountId in visibleAccountIds) {
            true -> toDefaultCurrency(transaction.targetAmount ?: transaction.sourceAmount, transaction.targetCurrency)
            false -> 0.0
        }
        return incoming - outgoing
    }

    private fun toDefaultCurrency(amount: Double, currency: Currency): Double {
        val defaultCurrency = settings.defaultCurrency
        if (currency == defaultCurrency) return amount

        val fxRate = fxRates.filter { it.baseCcy == currency }
            .firstOrNull { it.targetCcy == defaultCurrency } ?: FxRate()
        return amount * fxRate.rate
    }
}
