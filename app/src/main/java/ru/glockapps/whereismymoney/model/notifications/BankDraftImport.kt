package ru.glockapps.whereismymoney.model.notifications

import androidx.room.withTransaction
import ru.glockapps.whereismymoney.model.database.AppDatabase
import ru.glockapps.whereismymoney.model.database.entities.BankDraft
import ru.glockapps.whereismymoney.model.database.entities.BankNotification
import ru.glockapps.whereismymoney.model.enums.transaction.TransactionType
import java.time.LocalDateTime
import java.util.UUID

internal enum class DraftImport { ADDED, DUPLICATE, UNRECOGNIZED, PAUSED }
internal enum class ManualDraftResult { CREATED, NO_MATCH, MULTIPLE }

/** An explicit submission creates a fresh draft without recording an SMS or notification receipt. */
internal suspend fun AppDatabase.createManualDraft(text: String): ManualDraftResult = withTransaction {
    val dao = bankNotificationDao()
    val messages = dao.availableChannels().map(::BankNotificationParser).recognize(text)
    if (messages.isEmpty()) return@withTransaction ManualDraftResult.NO_MATCH
    if (messages.size > 1) return@withTransaction ManualDraftResult.MULTIPLE

    val draft = draftFor(messages.single())
    val notification = BankNotification(UUID.randomUUID().toString(), "manual", LocalDateTime.now(), draft)
    check(dao.insert(notification) != -1L)
    ManualDraftResult.CREATED
}

private suspend fun AppDatabase.draftFor(message: RecognizedMessage): BankDraft {
    val source = message.parser.source
    val parsed = message.parsed
    val rule = when (parsed.type) {
        TransactionType.EXPENSE, TransactionType.REFUND -> notificationRuleDao().match(message.fullText)
        else -> null
    }
    return BankDraft(
        accountId = source.channel.accountId,
        type = parsed.type,
        amount = parsed.amount,
        currency = parsed.currency,
        merchant = parsed.merchant,
        suggestedCategoryId = rule?.categoryId,
        suggestedSubcategoryId = rule?.subcategoryId,
        targetAccountId = source.channel.targetAccountId,
        targetCurrency = source.targetCurrency,
    )
}

/** Recheck the automatic source in the transaction that saves the draft. */
internal suspend fun AppDatabase.importBankDraft(
    id: String,
    packageName: String,
    message: RecognizedMessage,
    postedAt: LocalDateTime,
    sms: Boolean = false,
): DraftImport {
    val dao = bankNotificationDao()
    if (message.parser.source !in dao.activeChannels(sms)) return DraftImport.PAUSED

    val draft = draftFor(message)
    if (dao.insert(BankNotification(id, packageName, postedAt, draft)) != -1L) return DraftImport.ADDED

    // Rechecking a pending draft can also clear a suggestion when its rule no longer matches.
    val existing = dao.pendingById(id) ?: return DraftImport.DUPLICATE
    val previous = existing.draft ?: return DraftImport.DUPLICATE
    if (existing.packageName == packageName && previous.accountId == draft.accountId && previous.type == draft.type &&
        previous.targetAccountId == draft.targetAccountId && previous.targetCurrency == draft.targetCurrency &&
        previous.currency == draft.currency && previous.merchant == draft.merchant && previous.amount.compareTo(draft.amount) == 0
    ) {
        val updated = previous.copy(
            suggestedCategoryId = draft.suggestedCategoryId,
            suggestedSubcategoryId = draft.suggestedSubcategoryId,
        )
        if (previous != updated) dao.update(existing.copy(draft = updated))
    }
    return DraftImport.DUPLICATE
}
