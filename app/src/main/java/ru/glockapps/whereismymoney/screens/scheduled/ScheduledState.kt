package ru.glockapps.whereismymoney.screens.scheduled

import ru.glockapps.whereismymoney.common.ext.getNextDateType
import ru.glockapps.whereismymoney.common.models.currency.PriceFormatter
import ru.glockapps.whereismymoney.model.database.entities.Account
import ru.glockapps.whereismymoney.model.database.entities.Category
import ru.glockapps.whereismymoney.model.database.entities.FxRate
import ru.glockapps.whereismymoney.model.database.entities.ScheduledTransaction
import ru.glockapps.whereismymoney.model.database.entities.Settings
import ru.glockapps.whereismymoney.model.enums.scheduled.NextDateType
import ru.glockapps.whereismymoney.model.enums.transaction.TransactionType

data class ScheduledState(
    val transactions: List<ScheduledTransaction> = emptyList(),
    val accounts: List<Account> = emptyList(),
    val categories: List<Category> = emptyList(),
    val fxRates: List<FxRate> = emptyList(),
    val settings: Settings = Settings(1, false, PriceFormatter.DEFAULT_CURRENCY),

    val selectedTransaction: ScheduledTransaction? = null,
    val showingContextMenu: Boolean = false,
    val removingTransaction: Boolean = false
) {
    val transactionsGrouped: Map<NextDateType, List<ScheduledTransaction>>
        get() = transactions.sortedBy { it.realNextDate }.groupBy { it.realNextDate.getNextDateType() }

    fun getAccount(id: Int): Account =
        accounts.firstOrNull { it.id == id } ?: Account()

    fun getCategory(id: Int): Category =
        categories.firstOrNull { it.id == id } ?: Category()

    /** Net sum of incomes/refunds minus expenses in the default currency. Transfers are ignored */
    fun sumUp(transactions: List<ScheduledTransaction>): Double =
        transactions.sumOf { transaction ->
            val amount = toDefaultCurrency(transaction)
            when (transaction.type) {
                TransactionType.INCOME, TransactionType.REFUND -> amount
                TransactionType.EXPENSE -> -amount
                else -> 0.0
            }
        }

    private fun toDefaultCurrency(transaction: ScheduledTransaction): Double {
        val defaultCurrency = settings.defaultCurrency
        if (transaction.sourceCurrency == defaultCurrency) return transaction.sourceAmount

        val fxRate = fxRates.filter { it.baseCcy == transaction.sourceCurrency }
            .firstOrNull { it.targetCcy == defaultCurrency } ?: FxRate()
        return transaction.sourceAmount * fxRate.rate
    }
}
