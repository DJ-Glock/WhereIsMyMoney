package ru.glockapps.whereismymoney.model.notifications

import android.app.Notification
import android.os.Process
import android.service.notification.StatusBarNotification
import androidx.room.withTransaction
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.glockapps.whereismymoney.common.ext.toAmount
import ru.glockapps.whereismymoney.model.database.entities.BankChannel
import ru.glockapps.whereismymoney.model.database.entities.FxRateOverride
import ru.glockapps.whereismymoney.model.enums.category.CategoryType
import ru.glockapps.whereismymoney.model.enums.transaction.DecimalSeparator
import ru.glockapps.whereismymoney.model.enums.transaction.TransactionType
import ru.glockapps.whereismymoney.screens.drafts.DraftsViewModel
import ru.glockapps.whereismymoney.screens.settings.notifications.NotificationImportEvent
import ru.glockapps.whereismymoney.screens.settings.notifications.NotificationImportViewModel
import ru.glockapps.whereismymoney.screens.transactions.addedit.AddEditTransactionEvent
import ru.glockapps.whereismymoney.screens.transactions.addedit.AddEditTransactionViewModel
import ru.glockapps.whereismymoney.screens.transactions.addedit.TransactionSaveState
import ru.glockapps.whereismymoney.testing.DatabaseTest
import ru.glockapps.whereismymoney.testing.assertDecimalsEqual
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Currency
import ru.glockapps.whereismymoney.R.string as AppText

@OptIn(ExperimentalCoroutinesApi::class)
class BankNotificationImportTest : DatabaseTest() {
    private val dao get() = db.bankNotificationDao()

    @Suppress("DEPRECATION")
    private fun notification(
        text: String = PAYMENT,
        bigText: String? = null,
        source: String = "de.number26.android",
        posted: Long = POSTED,
        eventTime: Long = posted,
        summary: Boolean = false,
    ): StatusBarNotification {
        val notification = Notification().apply {
            `when` = eventTime
            if (summary) flags = flags or Notification.FLAG_GROUP_SUMMARY
            extras.putCharSequence(Notification.EXTRA_TEXT, text)
            if (bigText != null) extras.putCharSequence(Notification.EXTRA_BIG_TEXT, bigText)
        }
        return StatusBarNotification(
            source, source, 42, null, Process.myUid(), Process.myPid(), 0, notification, Process.myUserHandle(), posted,
        )
    }

    private val paymentChannel = BankChannel(
        name = "Payment",
        pattern = "Your payment of € \$AMOUNT to \$MERCHANT has been successfully processed.",
        accountId = 1,
    )

    private suspend fun enable() {
        insertAccount(1, balance = BigDecimal("100"))
        assertTrue(dao.saveChannel(paymentChannel))
        assertTrue(
            dao.saveChannel(
                BankChannel(
                    name = "Refund",
                    type = TransactionType.REFUND,
                    pattern = "Your refund of € \$AMOUNT from \$MERCHANT has been successfully processed.",
                    accountId = 1,
                ),
            ),
        )
        db.settingsDao().updateImportNotifications(true)
    }

    private suspend fun pending() = dao.pending().first()

    private fun draftsViewModel(importer: BankNotificationImporter) = DraftsViewModel(
        db,
        setOf(BankNotificationScanner { importer.scan { error("Already connected") } }),
    )

    private fun TestScope.editor(id: String): AddEditTransactionViewModel {
        val editor = AddEditTransactionViewModel(db)
        keepCollecting(editor.state)
        editor.onEvent(AddEditTransactionEvent.SetBankDraftId(id))
        advanceUntilIdle()
        return editor
    }

    @Test
    fun `manual check creates one editable draft per submission with automatic import off`() = dbTest {
        insertAccount(1, balance = BigDecimal("100"), currency = Currency.getInstance("EUR"))
        insertAccount(2)
        insertCategory(10)
        insertCategory(11, parentCategoryId = 10)
        val channel = paymentChannel.copy(
            pattern = "Your payment of €\$AMOUNT to \$MERCHANT has been successfully processed.",
            decimalSeparator = DecimalSeparator.DOT,
        )
        assertTrue(dao.saveChannel(channel))
        assertTrue(dao.saveChannel(paymentChannel.copy(name = "Other", accountId = 2)))
        assertTrue(db.notificationRuleDao().save(null, "REWE|edeka", 10, 11))

        val settings = NotificationImportViewModel(db)
        keepCollecting(settings.state)
        val message = "Your payment of €35.55 to EDEKA 5517 has been successfully processed."
        settings.onEvent(NotificationImportEvent.SetMessage(message))
        repeat(2) { settings.onEvent(NotificationImportEvent.CreateDraft) }
        advanceUntilIdle()

        val item = pending().single()
        val draft = requireNotNull(item.draft)
        assertEquals(1, draft.accountId)
        assertEquals(TransactionType.EXPENSE, draft.type)
        assertDecimalsEqual(BigDecimal("35.55"), draft.amount)
        assertEquals("EDEKA 5517", draft.merchant)
        assertEquals(10, draft.suggestedCategoryId)
        assertEquals(11, draft.suggestedSubcategoryId)
        assertEquals("EDEKA 5517", editor(item.id).state.value.comment)
        assertEquals("", settings.state.value.message)
        assertEquals(AppText.manual_draft_created, lastSnackbarResource())

        settings.onEvent(NotificationImportEvent.SetMessage(message))
        settings.onEvent(NotificationImportEvent.CreateDraft)
        advanceUntilIdle()
        assertEquals(2, pending().size)
        val saved = db.settingsDao().selectSettingsOnce()
        assertFalse(saved.importNotifications)
        assertFalse(saved.importSms)
        assertTrue(transactions().isEmpty())
        assertDecimalsEqual(BigDecimal("100"), balanceOf(1))
    }

    @Test
    fun `manual check keeps unmatched and combined messages for correction without creating drafts`() = dbTest {
        insertAccount(1)
        assertTrue(dao.saveChannel(paymentChannel.copy(decimalSeparator = DecimalSeparator.DOT)))
        val settings = NotificationImportViewModel(db)
        keepCollecting(settings.state)

        val wrongSeparator = PAYMENT.replace("30.48", "30,48")
        settings.onEvent(NotificationImportEvent.SetMessage(wrongSeparator))
        settings.onEvent(NotificationImportEvent.CreateDraft)
        advanceUntilIdle()
        assertEquals(AppText.manual_draft_no_match, lastSnackbarResource())
        assertEquals(wrongSeparator, settings.state.value.message)

        val combined = "$PAYMENT\n$PAYMENT"
        settings.onEvent(NotificationImportEvent.SetMessage(combined))
        settings.onEvent(NotificationImportEvent.CreateDraft)
        advanceUntilIdle()
        assertEquals(AppText.manual_draft_multiple, lastSnackbarResource())
        assertEquals(combined, settings.state.value.message)
        assertTrue(pending().isEmpty())
    }

    @Test
    fun `manual multiline transfer uses both currencies and skips archived destinations`() = dbTest {
        insertAccount(1, currency = Currency.getInstance("EUR"))
        val target = insertAccount(2, currency = Currency.getInstance("USD"))
        assertTrue(dao.saveChannel(transferChannel))
        val message = "Sent 10\nto Savings"

        assertEquals(ManualDraftResult.CREATED, db.createManualDraft(message))
        val draft = requireNotNull(pending().single().draft)
        assertEquals(TransactionType.TRANSFER, draft.type)
        assertEquals(2, draft.targetAccountId)
        assertEquals(Currency.getInstance("EUR"), draft.currency)
        assertEquals(target.currency, draft.targetCurrency)
        assertEquals("Savings", draft.merchant)

        db.accountDao().update(target.copy(closeTime = LocalDateTime.now()))
        assertEquals(ManualDraftResult.NO_MATCH, db.createManualDraft(message))
        assertEquals(1, pending().size)
        assertTrue(transactions().isEmpty())
    }

    @Test
    fun `a payment without a matching rule creates a draft with no category selected`() = dbTest {
        enable()
        insertCategory(10)
        insertCategory(11, parentCategoryId = 10)
        assertTrue(db.notificationRuleDao().save(null, "AMAZON", 10, 11))
        val importer = BankNotificationImporter(db)
        importer.receive(notification(bigText = "AMAZON"))
        val item = pending().single()
        val draft = requireNotNull(item.draft)
        assertNull(draft.suggestedCategoryId)
        assertNull(draft.suggestedSubcategoryId)
        val state = editor(item.id).state.value
        assertNull(state.activeLine.parentCategoryId)
        assertNull(state.childCategory)
        assertEquals("LEDO", state.comment)
    }

    @Test
    fun `a phrase with ordinary spaces matches a bank message with nonbreaking spaces`() = dbTest {
        enable()
        insertCategory(10)
        insertCategory(11, parentCategoryId = 10)
        val rules = db.notificationRuleDao()
        assertTrue(rules.save(null, "aral tankstelle", 10, 11))
        val importer = BankNotificationImporter(db)
        val message = PAYMENT.replace("LEDO", "Aral\u00A0\u202FTankstelle")
        importer.receive(notification(text = message))
        val item = pending().single()
        val draft = requireNotNull(item.draft)
        assertEquals(10, draft.suggestedCategoryId)
        assertEquals(11, draft.suggestedSubcategoryId)
        val state = editor(item.id).state.value
        assertEquals(10, state.parentCategory?.id)
        assertEquals(11, state.childCategory?.id)

        rules.delete(rules.observeRules().first().single().id)
        importer.connect { listOf(notification(text = message)) }
        assertEquals(NotificationScan.Result(duplicates = 1), importer.scan {})
        val refreshed = pending().single()
        assertEquals(item.id, refreshed.id)
        assertEquals(draft.copy(suggestedCategoryId = null, suggestedSubcategoryId = null), refreshed.draft)
        assertNull(editor(item.id).state.value.parentCategory)
        assertTrue(transactions().isEmpty())
    }

    @Test
    fun `rules match the full payment text while only the merchant goes into the note`() = dbTest {
        enable()
        insertCategory(10)
        insertCategory(11, parentCategoryId = 10)
        insertCategory(20)
        val rules = db.notificationRuleDao()
        rules.save(null, "REWE|payment of|EDEKA", 10, 11)
        rules.save(null, "ledo", 20, null)
        val importer = BankNotificationImporter(db)
        importer.receive(notification(bigText = "Unrelated title"))
        val item = pending().single()
        val drafts = draftsViewModel(importer)
        keepCollecting(drafts.state)
        assertEquals("Category 10 › Category 11", drafts.state.value.categoryFor(item))
        val vm = editor(item.id)
        assertEquals(10, vm.state.value.parentCategory?.id)
        assertEquals(11, vm.state.value.childCategory?.id)
        assertEquals("LEDO", vm.state.value.comment)
        assertTrue(transactions().isEmpty())
        vm.onEvent(AddEditTransactionEvent.SetParentCategoryId(20))
        advanceUntilIdle()
        vm.onEvent(AddEditTransactionEvent.SaveTransaction)
        advanceUntilIdle()
        assertEquals(20, transactions().single().categoryId)
    }

    @Test
    fun `rereading updates only pending suggestions and never restores a processed refund`() = dbTest {
        enable()
        insertCategory(10)
        insertCategory(11, parentCategoryId = 10)
        insertCategory(20)
        val importer = BankNotificationImporter(db)
        importer.connect { listOf(notification(text = REFUND)) }
        val rules = db.notificationRuleDao()
        rules.save(null, "paypal", 20, null)
        rules.save(null, "refund of", 10, 11)
        importer.receive(notification(text = REFUND))
        val id = pending().single().id
        assertEquals(20, pending().single().draft?.suggestedCategoryId)
        rules.move(rules.observeRules().first().last().id, up = true)
        assertEquals(NotificationScan.Result(duplicates = 1), importer.scan {})
        val vm = editor(id)
        assertEquals(10, vm.state.value.parentCategory?.id)
        assertEquals(11, vm.state.value.childCategory?.id)
        vm.onEvent(AddEditTransactionEvent.SaveTransaction)
        advanceUntilIdle()
        assertEquals(11, transactions().single().categoryId)
        assertDecimalsEqual(BigDecimal("101"), balanceOf(1))
        assertEquals(NotificationScan.Result(duplicates = 1), importer.scan {})
        assertTrue(pending().isEmpty())
    }

    @Test
    fun `parent only rule still requires the reviewer to select an available child`() = dbTest {
        enable()
        insertCategory(10)
        insertCategory(11, parentCategoryId = 10)
        db.notificationRuleDao().save(null, "LEDO", 10, null)
        BankNotificationImporter(db).receive(notification())
        val vm = editor(pending().single().id)
        assertEquals(10, vm.state.value.parentCategory?.id)
        assertNull(vm.state.value.childCategory)
        vm.onEvent(AddEditTransactionEvent.SaveTransaction)
        advanceUntilIdle()
        assertTrue(vm.state.value.showingSubcategoryRequiredDialog)
        assertTrue(transactions().isEmpty())
    }

    @Test
    fun `an archived suggestion cannot preselect an invalid category`() = dbTest {
        enable()
        val category = insertCategory(10)
        db.notificationRuleDao().save(null, "LEDO", 10, null)
        BankNotificationImporter(db).receive(notification())
        db.categoryDao().update(category.copy(archived = true))
        val vm = editor(pending().single().id)
        assertNull(vm.state.value.parentCategory)
        assertNull(vm.state.value.childCategory)
    }

    @Test
    fun `reading active notifications reports results and never recreates existing or discarded drafts`() = dbTest {
        enable()
        val importer = BankNotificationImporter(db)
        importer.connect {
            listOf(
                notification(bigText = "N26"),
                notification(text = REFUND, posted = POSTED + 1),
                notification(text = "Payment declined", posted = POSTED + 2),
                notification(summary = true),
            )
        }
        val drafts = draftsViewModel(importer)
        keepCollecting(drafts.state)
        drafts.refresh()
        advanceUntilIdle()
        assertEquals(NotificationScan.Result(added = 2, unrecognized = 1), drafts.state.value.scan)
        assertEquals(listOf(TransactionType.REFUND, TransactionType.EXPENSE), pending().map { it.draft?.type })

        dao.finish(pending().first().id)
        importer.receive(notification())
        drafts.refresh()
        advanceUntilIdle()
        assertEquals(NotificationScan.Result(duplicates = 2, unrecognized = 1), drafts.state.value.scan)
        assertEquals("LEDO", pending().single().draft?.merchant)
        assertTrue(transactions().isEmpty())
        assertDecimalsEqual(BigDecimal("100"), balanceOf(1))
    }

    @Test
    fun `live delivery and repeated taps during an active scan create a single draft`() = dbTest {
        enable()
        val importer = BankNotificationImporter(db)
        var reads = 0
        importer.connect {
            reads++
            launch { importer.receive(notification(bigText = "N26")) }
            listOf(notification())
        }
        val drafts = draftsViewModel(importer)
        keepCollecting(drafts.state)
        repeat(2) { drafts.refresh() }
        advanceUntilIdle()
        assertEquals(1, reads)
        val result = drafts.state.value.scan as NotificationScan.Result
        assertEquals(1, result.total)
        assertEquals(1, result.added + result.duplicates)
        assertEquals("LEDO", pending().single().draft?.merchant)
        assertTrue(transactions().isEmpty())
    }

    @Test
    fun `reader failures are reported without blocking a retry`() = dbTest {
        enable()
        val importer = BankNotificationImporter(db)
        val drafts = draftsViewModel(importer)
        keepCollecting(drafts.state)
        importer.connect { throw SecurityException() }
        drafts.refresh()
        advanceUntilIdle()
        assertEquals(NotificationScan.Disconnected, drafts.state.value.scan)
        importer.connect { error("Read failed") }
        drafts.refresh()
        advanceUntilIdle()
        assertEquals(NotificationScan.Failed, drafts.state.value.scan)
        importer.connect { listOf(notification()) }
        drafts.refresh()
        advanceUntilIdle()
        assertEquals(NotificationScan.Result(added = 1), drafts.state.value.scan)
        assertEquals(1, pending().size)
    }

    @Test
    fun `scan distinguishes an empty list from a disconnected listener and requests reconnection`() = dbTest {
        enable()
        val importer = BankNotificationImporter(db)
        assertEquals(NotificationScan.Disconnected, importer.scan {})
        val oldReader: NotificationReader = { null }
        assertEquals(NotificationScan.Disconnected, importer.scan { importer.connect(oldReader) })
        importer.connect { emptyList() }
        importer.disconnect(oldReader)
        assertEquals(NotificationScan.Result(), importer.scan { error("Already connected") })
    }

    @Test
    fun `scan checks opt-in and account before reading even after reconnection`() = dbTest {
        val importer = BankNotificationImporter(db)
        assertEquals(NotificationScan.Paused, importer.scan { error("Import disabled") })
        enable()
        val result = importer.scan {
            backgroundScope.launch {
                db.settingsDao().updateImportNotifications(false)
                importer.connect { error("Import disabled while reconnecting") }
            }
        }
        assertEquals(NotificationScan.Paused, result)
        assertTrue(pending().isEmpty())
    }

    @Test
    fun `any currency is available but archived accounts cannot be selected and import needs opt in`() = dbTest {
        val importer = BankNotificationImporter(db)
        insertAccount(1)
        insertAccount(2, currency = Currency.getInstance("USD"))
        val closed = insertAccount(3)
        db.accountDao().update(closed.copy(closeTime = LocalDateTime.now()))
        val settings = NotificationImportViewModel(db)
        keepCollecting(settings.state)
        assertEquals(listOf(1, 2), settings.state.value.accounts.map { it.id })
        assertFalse(dao.saveChannel(paymentChannel.copy(accountId = 3)))
        settings.onEvent(NotificationImportEvent.Save(paymentChannel))
        advanceUntilIdle()
        assertFalse(settings.state.value.enabled)
        importer.receive(notification())
        assertTrue(pending().isEmpty())

        settings.onEvent(NotificationImportEvent.SetEnabled(true))
        advanceUntilIdle()
        importer.receive(notification())
        settings.onEvent(NotificationImportEvent.SetEnabled(false))
        advanceUntilIdle()
        importer.receive(notification(posted = POSTED + 1000))
        assertEquals(1, pending().size)
        assertTrue(transactions().isEmpty())
    }

    @Test
    fun `summary and unrelated messages from any app are ignored`() = dbTest {
        enable()
        val importer = BankNotificationImporter(db)
        importer.receive(notification(source = "another.app", text = "Not a payment"))
        importer.receive(notification(summary = true))
        importer.receive(notification(text = "Payment declined"))
        importer.receive(notification(text = ""))
        assertTrue(pending().isEmpty())
        assertDecimalsEqual(BigDecimal("100"), balanceOf(1))
    }

    @Test
    fun `expanded text is parsed once and switching accounts leaves earlier drafts alone`() = dbTest {
        enable()
        insertAccount(2)
        val importer = BankNotificationImporter(db)
        importer.receive(notification(text = "Your payment…", bigText = PAYMENT))
        importer.receive(notification(posted = POSTED + 1, eventTime = POSTED))
        val first = pending().single()
        val details = requireNotNull(first.draft)
        assertEquals(1, details.accountId)
        assertEquals("LEDO", details.merchant)
        assertEquals(TransactionType.EXPENSE, details.type)
        assertEquals(Currency.getInstance("EUR"), details.currency)
        assertDecimalsEqual(BigDecimal("30.48"), details.amount)
        assertEquals(LocalDateTime.ofInstant(Instant.ofEpochMilli(POSTED), ZoneId.systemDefault()), first.postedAt)

        val settings = NotificationImportViewModel(db)
        keepCollecting(settings.state)
        settings.onEvent(NotificationImportEvent.Save(dao.channels().first().copy(accountId = 2)))
        advanceUntilIdle()
        importer.receive(notification(posted = POSTED + 1000))
        assertEquals(listOf(2, 1), pending().map { it.draft?.accountId })
        assertTrue(transactions().isEmpty())
        assertDecimalsEqual(BigDecimal("100"), balanceOf(1))
    }

    @Test
    fun `dismissal forgets the draft and repeat delivery does not recreate it`() = dbTest {
        enable()
        val importer = BankNotificationImporter(db)
        importer.receive(notification())
        val id = pending().single().id
        val drafts = draftsViewModel(importer)
        keepCollecting(drafts.state)
        drafts.dismiss(id)
        advanceUntilIdle()
        importer.receive(notification())
        assertTrue(pending().isEmpty())
        assertTrue(transactions().isEmpty())
        assertDecimalsEqual(BigDecimal("100"), balanceOf(1))
        assertEquals(TransactionSaveState.DRAFT_UNAVAILABLE, editor(id).state.value.saveState)
    }

    @Test
    fun `archived accounts pause import and new drafts follow the current currency`() = dbTest {
        enable()
        val importer = BankNotificationImporter(db)
        importer.receive(notification())
        val id = pending().single().id
        val account = db.accountDao().selectAccountByIdOnce(1)
        db.accountDao().update(account.copy(closeTime = LocalDateTime.now()))
        importer.receive(notification(posted = POSTED + 1000))
        assertNull(dao.reviewableById(id))
        assertEquals(1, pending().size)
        db.accountDao().update(account.copy(currency = Currency.getInstance("USD")))
        importer.receive(notification(posted = POSTED + 2000))
        assertNull(dao.reviewableById(id))
        assertEquals(2, pending().size)
        assertEquals(Currency.getInstance("USD"), pending().first().draft?.currency)
        db.accountDao().delete(account)
        assertTrue(dao.channels().isEmpty())
        assertTrue(pending().isEmpty())
    }

    @Test
    fun `editor requires a category and can post the expense only once`() = dbTest {
        enable()
        insertCategory(10)
        val importer = BankNotificationImporter(db)
        importer.receive(notification())
        val draft = pending().single()
        val first = editor(draft.id)
        val second = editor(draft.id)
        val state = first.state.value
        assertEquals(1, state.sourceAccount?.id)
        assertEquals(draft.postedAt, state.dateTime)
        assertEquals("LEDO", state.comment)
        assertDecimalsEqual(BigDecimal("30.48"), state.amount.toAmount())
        first.onEvent(AddEditTransactionEvent.SaveTransaction)
        advanceUntilIdle()
        assertEquals(1, pending().size)
        assertTrue(transactions().isEmpty())
        for (vm in listOf(first, second)) {
            vm.onEvent(AddEditTransactionEvent.SetParentCategoryId(10))
            vm.onEvent(AddEditTransactionEvent.SaveTransaction)
            advanceUntilIdle()
        }
        assertEquals(TransactionSaveState.SAVED, first.state.value.saveState)
        assertEquals(TransactionSaveState.DRAFT_UNAVAILABLE, second.state.value.saveState)
        assertEquals(TransactionType.EXPENSE, transactions().single().type)
        assertDecimalsEqual(BigDecimal("69.52"), balanceOf(1))
        importer.receive(notification())
        assertTrue(pending().isEmpty())
    }

    @Test
    fun `archiving the account while reviewing prevents posting and preserves the draft`() = dbTest {
        enable()
        insertCategory(10)
        BankNotificationImporter(db).receive(notification())
        val id = pending().single().id
        val vm = editor(id)
        vm.onEvent(AddEditTransactionEvent.SetParentCategoryId(10))
        val account = db.accountDao().selectAccountByIdOnce(1)
        db.accountDao().update(account.copy(closeTime = LocalDateTime.now()))
        advanceUntilIdle()
        vm.onEvent(AddEditTransactionEvent.SaveTransaction)
        advanceUntilIdle()
        assertTrue(transactions().isEmpty())
        assertEquals(id, pending().single().id)
        assertDecimalsEqual(BigDecimal("100"), balanceOf(1))
    }

    @Test
    fun `changing the account and disabling import together cannot re-enable it`() = dbTest {
        enable()
        insertAccount(2)
        val importer = BankNotificationImporter(db)
        val settings = NotificationImportViewModel(db)
        keepCollecting(settings.state)
        val changed = dao.channels().first().copy(accountId = 2)
        settings.onEvent(NotificationImportEvent.SetEnabled(false))
        settings.onEvent(NotificationImportEvent.Save(changed))
        advanceUntilIdle()
        assertEquals(2, settings.state.value.channels.first().accountId)
        assertFalse(settings.state.value.enabled)
        importer.receive(notification())
        assertTrue(pending().isEmpty())
    }

    @Test
    fun `reviewing a refund uses expense categories and credits the selected account`() = dbTest {
        enable()
        insertCategory(10)
        BankNotificationImporter(db).receive(notification(text = REFUND))
        val vm = editor(pending().single().id)
        vm.onEvent(AddEditTransactionEvent.SwitchSchedulingTransaction)
        vm.onEvent(AddEditTransactionEvent.SwitchEditTransactionType)
        vm.onEvent(AddEditTransactionEvent.SetParentCategoryId(10))
        vm.onEvent(AddEditTransactionEvent.SaveTransaction)
        advanceUntilIdle()
        val transaction = transactions().single()
        assertEquals(TransactionType.REFUND, transaction.type)
        assertEquals("PAYPAL *EBAY DE", transaction.comment)
        assertDecimalsEqual(BigDecimal("101"), balanceOf(1))
        assertTrue(pending().isEmpty())
    }

    @Test
    fun `a failed transaction leaves the notification available to retry`() = dbTest {
        enable()
        BankNotificationImporter(db).receive(notification())
        val id = pending().single().id
        try {
            db.withTransaction {
                assertTrue(dao.finish(id))
                throw IllegalStateException("Simulated failure")
            }
        } catch (_: IllegalStateException) {
            assertEquals(id, pending().single().id)
        }
    }

    @Test
    fun `a wildcard leaves the note empty and uses the entire message for rules from any app`() = dbTest {
        enable()
        val channels = dao.channels()
        for (channel in channels) {
            assertTrue(dao.saveChannel(channel.copy(pattern = channel.pattern.replace("\$MERCHANT", ".*"))))
        }
        insertCategory(10)
        assertTrue(db.notificationRuleDao().save(null, "payment of", 10, null))
        val importer = BankNotificationImporter(db)
        importer.receive(notification(source = "another.app"))
        val item = pending().single()
        assertEquals("another.app", item.packageName)
        assertEquals(10, item.draft?.suggestedCategoryId)
        assertEquals("", editor(item.id).state.value.comment)
        importer.receive(notification(text = REFUND, posted = POSTED + 1))
        assertEquals(TransactionType.REFUND, pending().first().draft?.type)
        assertEquals("", pending().first().draft?.merchant)
    }

    @Test
    fun `channel order chooses one account per notification and preserves old drafts`() = dbTest {
        val rub = Currency.getInstance("RUB")
        insertAccount(1, currency = rub)
        insertAccount(2, currency = rub)
        val general = BankChannel(name = " Карта ", pattern = "*9890 Оплата .*: \$AMOUNTRUB .*", accountId = 1)
        assertTrue(dao.saveChannel(general))
        assertFalse(dao.saveChannel(general.copy(name = "карта", accountId = 2)))
        assertFalse(dao.saveChannel(general.copy(name = " ")))
        assertFalse(dao.saveChannel(general.copy(name = "bad", pattern = ".*")))
        assertFalse(dao.saveChannel(general.copy(name = "transfer", type = TransactionType.TRANSFER)))
        assertTrue(dao.saveChannel(general.copy(name = "MTS", pattern = "*9890 Оплата PAY.MTS.RU: \$AMOUNTRUB .*", accountId = 2)))
        db.settingsDao().updateImportNotifications(true)
        val importer = BankNotificationImporter(db)
        val text = "*9890 Оплата PAY.MTS.RU:123,45RUB OK"
        importer.receive(notification(text = text))
        val specific = dao.channels().last()
        dao.moveChannel(specific.id, up = true)
        importer.receive(notification(text = text))
        importer.receive(notification(text = text, posted = POSTED + 1))
        assertEquals(listOf(2, 1), pending().map { it.draft?.accountId })
        assertEquals(rub, pending().first().draft?.currency)
        assertDecimalsEqual(BigDecimal("123.45"), requireNotNull(pending().first().draft).amount)
        dao.deleteChannel(specific.id)
        assertEquals("Карта", dao.channels().single().name)
        assertEquals(2, pending().size)
    }

    @Test
    fun `a pattern pasted with line breaks is saved in one line`() = dbTest {
        insertAccount(1)
        assertTrue(dao.saveChannel(paymentChannel.copy(pattern = " Your payment\r\nof € \$AMOUNT\n\nto \$MERCHANT\u200B has been .*\n")))
        assertEquals("Your payment of € \$AMOUNT to \$MERCHANT has been .*", dao.channels().single().pattern)
        db.settingsDao().updateImportNotifications(true)
        BankNotificationImporter(db).receive(notification())
        assertEquals("LEDO", pending().single().draft?.merchant)
    }

    private val transferChannel = BankChannel(
        name = "Savings",
        type = TransactionType.TRANSFER,
        pattern = "Sent \$AMOUNT to \$MERCHANT",
        accountId = 1,
        targetAccountId = 2,
    )

    @Test
    fun `transfer requires another active account and clears it when changing type`() = dbTest {
        insertAccount(1)
        assertFalse(dao.saveChannel(transferChannel.copy(targetAccountId = null)))
        assertFalse(dao.saveChannel(transferChannel.copy(targetAccountId = 1)))
        assertFalse(dao.saveChannel(transferChannel))
        val target = insertAccount(2)
        assertTrue(dao.saveChannel(transferChannel))
        db.settingsDao().updateImportNotifications(true)
        assertEquals(2, dao.activeChannels().single().channel.targetAccountId)
        db.accountDao().update(target.copy(closeTime = LocalDateTime.now()))
        assertTrue(dao.activeChannels().isEmpty())
        assertFalse(dao.saveChannel(transferChannel.copy(name = "Archived")))
        val settings = NotificationImportViewModel(db)
        keepCollecting(settings.state)
        assertFalse(settings.state.value.hasActiveChannel)
        assertTrue(dao.saveChannel(dao.channels().single().copy(type = TransactionType.EXPENSE)))
        advanceUntilIdle()
        assertTrue(settings.state.value.hasActiveChannel)
        assertNull(dao.activeChannels().single().channel.targetAccountId)
    }

    @Test
    fun `transfer draft freezes both accounts and only review posts both sides once`() = dbTest {
        insertAccount(1, balance = BigDecimal("100"))
        insertAccount(2, balance = BigDecimal("5"))
        insertAccount(3)
        insertCategory(10)
        db.notificationRuleDao().save(null, "REWE|Savings", 10, null)
        assertTrue(dao.saveChannel(transferChannel))
        db.settingsDao().updateImportNotifications(true)
        val importer = BankNotificationImporter(db)
        val event = notification(text = "Sent 30.48 to Savings")
        importer.receive(event)
        assertTrue(dao.saveChannel(dao.channels().single().copy(targetAccountId = 3)))
        importer.receive(event)
        val item = pending().single()
        val draft = requireNotNull(item.draft)
        assertEquals(2, draft.targetAccountId)
        assertEquals(TransactionType.TRANSFER, draft.type)
        assertNull(draft.suggestedCategoryId)
        assertDecimalsEqual(BigDecimal("100"), balanceOf(1))
        assertDecimalsEqual(BigDecimal("5"), balanceOf(2))
        val vm = editor(item.id)
        vm.onEvent(AddEditTransactionEvent.SetTargetAccountId(3))
        advanceUntilIdle()
        assertEquals(2, vm.state.value.targetAccount?.id)
        assertEquals("Savings", vm.state.value.comment)
        assertTrue(vm.state.value.rate.isEmpty())
        vm.onEvent(AddEditTransactionEvent.SaveTransaction)
        advanceUntilIdle()
        val saved = transactions().single()
        assertEquals(TransactionType.TRANSFER, saved.type)
        assertEquals(2, saved.targetAccountId)
        assertNull(saved.fxRate)
        assertDecimalsEqual(BigDecimal("30.48"), requireNotNull(saved.targetAmount))
        assertDecimalsEqual(BigDecimal("69.52"), balanceOf(1))
        assertDecimalsEqual(BigDecimal("35.48"), balanceOf(2))
        assertDecimalsEqual(BigDecimal.ZERO, balanceOf(3))
        importer.receive(event)
        assertTrue(pending().isEmpty())
    }

    @Test
    fun `transfer draft uses the normal editable rate for the target currency`() = dbTest {
        val eur = Currency.getInstance("EUR")
        val usd = Currency.getInstance("USD")
        insertAccount(1, balance = BigDecimal("100"), currency = eur)
        insertAccount(2, currency = usd)
        db.fxRateOverrideDao().insert(listOf(FxRateOverride(baseCcy = eur, targetCcy = usd, rate = BigDecimal("1.25"))))
        assertTrue(dao.saveChannel(transferChannel))
        db.settingsDao().updateImportNotifications(true)
        BankNotificationImporter(db).receive(notification(text = "Sent 10 to Savings"))
        val item = pending().single()
        assertEquals(usd, item.draft?.targetCurrency)
        val vm = editor(item.id)
        assertDecimalsEqual(BigDecimal("12.50"), vm.state.value.targetAmount.toAmount())
        vm.onEvent(AddEditTransactionEvent.SelectRate)
        vm.onEvent(AddEditTransactionEvent.PressNumericButton("2"))
        advanceUntilIdle()
        vm.onEvent(AddEditTransactionEvent.SaveTransaction)
        advanceUntilIdle()
        val saved = transactions().single()
        assertEquals(usd, saved.targetCurrency)
        assertDecimalsEqual(BigDecimal("2"), requireNotNull(saved.fxRate))
        assertDecimalsEqual(BigDecimal("90"), balanceOf(1))
        assertDecimalsEqual(BigDecimal("20"), balanceOf(2))
    }

    @Test
    fun `stale transfer destinations cannot be reviewed or credited`() = dbTest {
        insertAccount(1, balance = BigDecimal("100"))
        val target = insertAccount(2)
        assertTrue(dao.saveChannel(transferChannel))
        db.settingsDao().updateImportNotifications(true)
        val importer = BankNotificationImporter(db)
        importer.receive(notification(text = "Sent 12.50 to Savings"))
        val item = pending().single()
        val drafts = draftsViewModel(importer)
        keepCollecting(drafts.state)
        val vm = editor(item.id)
        db.accountDao().update(target.copy(currency = Currency.getInstance("USD")))
        advanceUntilIdle()
        assertNull(dao.reviewableById(item.id))
        assertNull(drafts.state.value.accountFor(item))
        db.accountDao().update(target.copy(closeTime = LocalDateTime.now()))
        advanceUntilIdle()
        vm.onEvent(AddEditTransactionEvent.SaveTransaction)
        advanceUntilIdle()
        assertEquals(TransactionSaveState.DRAFT_UNAVAILABLE, vm.state.value.saveState)
        assertEquals(item, pending().single())
        assertTrue(transactions().isEmpty())
        assertDecimalsEqual(BigDecimal("100"), balanceOf(1))
        assertDecimalsEqual(BigDecimal.ZERO, balanceOf(2))
        db.accountDao().update(target)
        advanceUntilIdle()
        val reopened = editor(item.id)
        db.accountDao().delete(target)
        advanceUntilIdle()
        assertNull(reopened.state.value.targetAccount)
        reopened.onEvent(AddEditTransactionEvent.SaveTransaction)
        advanceUntilIdle()
        assertEquals(TransactionSaveState.DRAFT_UNAVAILABLE, reopened.state.value.saveState)
        assertTrue(dao.channels().isEmpty())
        assertTrue(pending().isEmpty())
        assertTrue(transactions().isEmpty())
        assertDecimalsEqual(BigDecimal("100"), balanceOf(1))
    }

    @Test
    fun `income ignores expense rules and credits the channel account only after review`() = dbTest {
        val usd = Currency.getInstance("USD")
        insertAccount(1, currency = usd)
        insertCategory(10)
        insertCategory(20, type = CategoryType.INCOME)
        db.notificationRuleDao().save(null, "ACME", 10, null)
        assertTrue(
            dao.saveChannel(
                BankChannel(name = "Pay", type = TransactionType.INCOME, pattern = "From \$MERCHANT: \$AMOUNT USD", accountId = 1),
            ),
        )
        db.settingsDao().updateImportNotifications(true)
        BankNotificationImporter(db).receive(notification(text = "From ACME: 100.25 USD", source = "pay.app"))
        val item = pending().single()
        assertNull(item.draft?.suggestedCategoryId)
        assertEquals("ACME", item.draft?.merchant)
        assertEquals(usd, item.draft?.currency)
        assertDecimalsEqual(BigDecimal.ZERO, balanceOf(1))
        val vm = editor(item.id)
        vm.onEvent(AddEditTransactionEvent.SetParentCategoryId(20))
        advanceUntilIdle()
        vm.onEvent(AddEditTransactionEvent.SaveTransaction)
        advanceUntilIdle()
        assertEquals(TransactionType.INCOME, transactions().single().type)
        assertDecimalsEqual(BigDecimal("100.25"), balanceOf(1))
    }

    companion object {
        private const val POSTED = 1_798_000_000_000L
        private const val PAYMENT = "Your payment of €30.48 to LEDO has been successfully processed."
        private const val REFUND = "Your refund of €1.00 from PAYPAL *EBAY DE has been successfully processed."
    }
}
