package com.monolith.finance.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.monolith.finance.core.datetime.IntervalUnit
import com.monolith.finance.core.money.Money
import com.monolith.finance.core.storage.AttachmentStore
import com.monolith.finance.data.local.MonolithDatabase
import com.monolith.finance.data.local.entity.AttachmentEntity
import com.monolith.finance.data.local.entity.CategoryEntity
import com.monolith.finance.domain.model.AccountType
import com.monolith.finance.domain.model.BillingCycle
import com.monolith.finance.domain.model.DomainException
import com.monolith.finance.domain.model.GoalType
import com.monolith.finance.domain.model.ImportPreviewRow
import com.monolith.finance.domain.model.ImportStatus
import com.monolith.finance.domain.model.LoanDirection
import com.monolith.finance.domain.model.LoanStatus
import com.monolith.finance.domain.model.OccurrenceStatus
import com.monolith.finance.domain.model.Subscription
import com.monolith.finance.domain.model.SubscriptionStatus
import com.monolith.finance.domain.usecase.ReportingCalculator
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.File
import java.nio.file.Files
import java.time.LocalDate
import java.util.concurrent.Executor

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class FinanceRepositoryTest {
    private lateinit var context: Context
    private lateinit var db: MonolithDatabase
    private lateinit var accountRepo: AccountRepositoryImpl
    private lateinit var txRepo: TransactionRepositoryImpl
    private lateinit var goalRepo: GoalRepositoryImpl
    private lateinit var loanRepo: LoanRepositoryImpl
    private lateinit var subRepo: SubscriptionRepositoryImpl
    private lateinit var instrumentRepo: InstrumentRepositoryImpl
    private lateinit var importRepo: ImportRepositoryImpl
    private lateinit var backupRepo: BackupRepositoryImpl
    private lateinit var store: AttachmentStore
    private lateinit var tempDir: File
    private var diningId = 0L
    private var otherExpenseId = 0L
    private var salaryId = 0L
    private var otherIncomeId = 0L

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        val direct = Executor { it.run() }
        db = Room.inMemoryDatabaseBuilder(context, MonolithDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryExecutor(direct)
            .setTransactionExecutor(direct)
            .build()
        tempDir = Files.createTempDirectory("monolith-files").toFile()
        store = AttachmentStore(tempDir)
        txRepo = TransactionRepositoryImpl(
            db, db.accountDao(), db.categoryDao(), db.ledgerDao(), db.transferGroupDao(),
            db.goalDao(), db.subscriptionDao(), db.attachmentDao(),
        )
        accountRepo = AccountRepositoryImpl(db.accountDao(), db.ledgerDao(), db.goalDao(), db)
        goalRepo = GoalRepositoryImpl(db, db.goalDao(), db.accountDao(), db.categoryDao(), db.ledgerDao(), txRepo)
        loanRepo = LoanRepositoryImpl(db, db.loanDao(), db.ledgerDao(), db.accountDao(), db.goalDao())
        subRepo = SubscriptionRepositoryImpl(
            db, db.subscriptionDao(), db.categoryDao(), db.accountDao(), db.instrumentDao(), db.ledgerDao(), db.goalDao(),
        )
        instrumentRepo = InstrumentRepositoryImpl(db.instrumentDao(), db.ledgerDao(), db.subscriptionDao())
        importRepo = ImportRepositoryImpl(
            db, db.importDao(), db.ledgerDao(), db.accountDao(), db.categoryDao(), db.goalDao(), db.attachmentDao(),
        )
        backupRepo = BackupRepositoryImpl(context, db, store)
        runBlocking {
            diningId = db.categoryDao().insert(CategoryEntity(name = "Dining", kind = "EXPENSE", icon = null, color = null, archivedAt = null, sortOrder = 0))
            otherExpenseId = db.categoryDao().insert(CategoryEntity(name = "Other", kind = "EXPENSE", icon = null, color = null, archivedAt = null, sortOrder = 1))
            salaryId = db.categoryDao().insert(CategoryEntity(name = "Salary", kind = "INCOME", icon = null, color = null, archivedAt = null, sortOrder = 2))
            otherIncomeId = db.categoryDao().insert(CategoryEntity(name = "Other income", kind = "INCOME", icon = null, color = null, archivedAt = null, sortOrder = 3))
        }
    }

    @After
    fun tearDown() {
        db.close()
        tempDir.deleteRecursively()
    }

    private suspend fun balance(accountId: Long): Money =
        Money(db.accountDao().balancePaise(accountId)!!)

    private suspend fun createAccount(
        name: String = "Main",
        opening: Money = Money(1_000_000),
        type: AccountType = AccountType.BANK,
    ): Long = accountRepo.create(name, "HDFC", type, opening, "4821", null, null)

    private fun expectFailure(block: suspend () -> Unit): String {
        var message: String? = null
        runBlocking {
            try {
                block()
                fail("Expected a DomainException")
            } catch (e: DomainException) {
                message = e.message
            }
        }
        assertNotNull(message)
        return message!!
    }

    @Test
    fun transferIsAtomicBalancedAndExcludedFromReports(): Unit = runBlocking {
        val a = createAccount("Main", Money(1_000_000))
        val b = createAccount("Savings", Money(0))
        txRepo.recordIncome(a, Money(100_000), 100, salaryId, "Salary", null, null)
        txRepo.recordExpense(a, Money(20_000), 101, diningId, "Lunch", null, null)
        val transfer = txRepo.recordTransfer(a, b, Money(50_000), 102, "Move to savings", null)
        assertEquals(1_030_000L, balance(a).paise)
        assertEquals(50_000L, balance(b).paise)
        assertEquals(1_080_000L, balance(a).paise + balance(b).paise)
        val groupEntries = txRepo.getGroupEntries(transfer.groupId)
        assertEquals(2, groupEntries.size)
        assertEquals(0L, groupEntries.sumOf { it.amount.paise })
        val entries = txRepo.getAllEntries()
        assertEquals(Money(20_000), ReportingCalculator.netSpending(entries, 100, 102))
        assertEquals(Money(100_000), ReportingCalculator.incomeTotal(entries, 100, 102))
        expectFailure { txRepo.recordTransfer(a, a, Money(100), 102, null) }
        expectFailure { txRepo.recordTransfer(a, b, Money(0), 102, null) }
    }

    @Test
    fun partialAndFullRefundsAreCapped(): Unit = runBlocking {
        val account = createAccount("Main", Money(1_000_000))
        val expenseId = txRepo.recordExpense(account, Money(100_000), 10, diningId, "Groceries", null, null)
        val partial = txRepo.recordRefund(expenseId, Money(30_000), null, 25, "Partial refund", null)
        assertEquals(Money(70_000), ReportingCalculator.netSpending(txRepo.getAllEntries(), 10, 10))
        assertEquals(Money(30_000), ReportingCalculator.cashFlow(txRepo.getAllEntries(), 25, 25).refunds)
        expectFailure { txRepo.recordRefund(expenseId, Money(70_001), null, 26, null, null) }
        txRepo.recordRefund(expenseId, Money(70_000), null, 26, "Full remaining", null)
        assertEquals(Money(0), ReportingCalculator.netSpending(txRepo.getAllEntries(), 10, 10))
        expectFailure { txRepo.recordRefund(expenseId, Money(1), null, 27, null, null) }
        expectFailure { txRepo.deleteEntry(expenseId) }
        txRepo.deleteEntry(partial)
        assertTrue(txRepo.getEntry(partial) == null)
    }

    @Test
    fun savingsGoalTrackedDoesNotTouchBalances(): Unit = runBlocking {
        val account = createAccount("Main", Money(1_000_000))
        val goalId = goalRepo.createGoal(
            GoalType.SAVINGS, "Japan", Money(200_000), 100, 200, null, null, "Trip",
        )
        goalRepo.addContribution(goalId, Money(25_000), null, 110, "Saved cash")
        goalRepo.addContribution(goalId, Money(15_000), null, 111, null)
        assertEquals(1_000_000L, balance(account).paise)
        val summary = goalRepo.observeSummary(goalId).first()!!
        assertEquals(Money(40_000), summary.progress)
        assertEquals(Money(0), summary.fundedTotal)
        assertEquals(Money(40_000), summary.trackingTotal)
        assertEquals(160_000L, summary.remaining.paise)
        // release tracked funds
        goalRepo.releaseFunds(goalId, Money(10_000), null, 112, "Release")
        assertEquals(Money(30_000), goalRepo.observeSummary(goalId).first()!!.progress)
        // delete blocked by history
        expectFailure { goalRepo.deleteGoal(goalId) }
    }

    @Test
    fun linkedSavingsGoalUsesFundingLedgerNotWholeBalance(): Unit = runBlocking {
        val main = createAccount("Main", Money(300_000))
        val savings = createAccount("Savings", Money(50_000))
        val goalId = goalRepo.createGoal(
            GoalType.SAVINGS, "Laptop", Money(150_000), 100, 200, null, savings, null,
        )
        // funding creates real transfer + funding entry
        goalRepo.addContribution(goalId, Money(30_000), main, 110, "Fund laptop")
        var summary = goalRepo.observeSummary(goalId).first()!!
        assertEquals(Money(30_000), summary.progress) // unrelated 50,000 opening balance is not counted
        assertEquals(Money(80_000), balance(savings))
        assertEquals(Money(270_000), balance(main))
        // same transfer entry cannot be attributed twice
        val funding = db.goalDao().getFunding(goalId).first()
        var duplicateRejected = false
        try {
            db.goalDao().insertFunding(
                com.monolith.finance.data.local.entity.GoalFundingEntryEntity(
                    goalId = goalId, accountId = savings, transferGroupId = funding.transferGroupId,
                    ledgerEntryId = funding.ledgerEntryId, deltaPaise = 1, dateEpochDay = 111,
                    note = null, createdAt = 0,
                ),
            )
        } catch (_: Exception) {
            duplicateRejected = true
        }
        assertTrue(duplicateRejected)
        // release via real transfer
        goalRepo.releaseFunds(goalId, Money(10_000), main, 112, "Release")
        summary = goalRepo.observeSummary(goalId).first()!!
        assertEquals(Money(20_000), summary.progress)
        assertEquals(Money(70_000), balance(savings))
        assertEquals(Money(280_000), balance(main))
        expectFailure { goalRepo.releaseFunds(goalId, Money(20_001), main, 113, null) }
        // earmarked funds cannot be spent/transferred away
        expectFailure { txRepo.recordExpense(savings, Money(70_001), 114, diningId, "Too much", null, null) }
        expectFailure { txRepo.recordTransfer(savings, main, Money(70_001), 114, null, null) }
        expectFailure { txRepo.recordAdjustment(savings, Money(-70_001), 114, "Adjust") }
        // tracking entries rejected for linked goal, spending goal rejected
        expectFailure { goalRepo.addContribution(goalId, Money(100), null, 115, null) }
        val spendingGoal = goalRepo.createGoal(GoalType.SPENDING, "Dining cap", Money(50_000), 100, 130, diningId, null, null)
        expectFailure { goalRepo.addContribution(spendingGoal, Money(100), null, 115, null) }
        // allocation goal stays informational
        val alloc = goalRepo.createGoal(GoalType.ALLOCATION, "Reserve", Money(100_000), 100, null, null, null, null)
        goalRepo.addContribution(alloc, Money(12_000), null, 115, null)
        assertEquals(Money(12_000), goalRepo.observeSummary(alloc).first()!!.progress)
        assertEquals(Money(280_000), balance(main))
    }

    @Test
    fun multipleLinkedGoalsCannotAttachSameFunds(): Unit = runBlocking {
        val main = createAccount("Main", Money(500_000))
        val vault = createAccount("Vault", Money(0))
        val goal1 = goalRepo.createGoal(GoalType.SAVINGS, "Goal 1", Money(100_000), 100, null, null, vault, null)
        val goal2 = goalRepo.createGoal(GoalType.SAVINGS, "Goal 2", Money(100_000), 100, null, null, vault, null)
        goalRepo.addContribution(goal1, Money(60_000), main, 101, null)
        goalRepo.addContribution(goal2, Money(40_000), main, 102, null)
        assertEquals(Money(60_000), goalRepo.observeSummary(goal1).first()!!.progress)
        assertEquals(Money(40_000), goalRepo.observeSummary(goal2).first()!!.progress)
        assertEquals(100_000L, db.goalDao().totalEarmarkedForAccountPaise(vault))
        expectFailure { txRepo.recordExpense(vault, Money(1), 103, diningId, "x", null, null) }
        expectFailure { txRepo.recordTransfer(vault, main, Money(1), 103, null, null) }
    }

    @Test
    fun spendingGoalUsesNetSpendingAttribution(): Unit = runBlocking {
        val account = createAccount("Main", Money(1_000_000))
        val goalId = goalRepo.createGoal(GoalType.SPENDING, "December dining", Money(50_000), 10, 30, diningId, null, null)
        val expense = txRepo.recordExpense(account, Money(30_000), 15, diningId, "Dinner", null, null)
        txRepo.recordExpense(account, Money(10_000), 16, otherExpenseId, "Other", null, null)
        txRepo.recordRefund(expense, Money(5_000), null, 40, "Refund")
        val summary = goalRepo.observeSummary(goalId).first()!!
        assertEquals(Money(25_000), summary.progress)
        // transfers/loan/adjustment never affect progress
        val other = createAccount("Other acct", Money(100_000))
        txRepo.recordTransfer(account, other, Money(10_000), 20, null, null)
        txRepo.recordAdjustment(account, Money(5_000), 21, "Adjust")
        assertEquals(Money(25_000), goalRepo.observeSummary(goalId).first()!!.progress)
    }

    @Test
    fun subscriptionOccurrencesAndConfirmationAreIdempotent(): Unit = runBlocking {
        val account = createAccount("Main", Money(1_000_000))
        val today = LocalDate.now()
        val anchor = today.minusMonths(1).toEpochDay()
        val subId = subRepo.createSubscription(
            Subscription(
                id = 0,
                name = "Cloud storage",
                provider = "Acme",
                amount = Money(49_900),
                billingCycle = BillingCycle.MONTHLY,
                intervalUnit = IntervalUnit.MONTH,
                intervalCount = 1,
                startDateEpochDay = anchor,
                categoryId = otherExpenseId,
                accountId = account,
                instrumentId = null,
                status = SubscriptionStatus.ACTIVE,
                reminderDaysBefore = 3,
                autoRenew = true,
                trialEndDateEpochDay = null,
                notes = null,
                createdAt = 0,
                archivedAt = null,
            ),
        )
        subRepo.ensureOccurrences()
        val firstCount = db.subscriptionDao().occurrenceCount(subId)
        assertTrue(firstCount >= 2)
        subRepo.ensureOccurrences()
        assertEquals(firstCount, db.subscriptionDao().occurrenceCount(subId))
        // Scheduled occurrences are not expenses
        assertEquals(0, txRepo.getAllEntries().count { it.kind.name == "EXPENSE" })
        val occurrence = db.subscriptionDao().getOccurrences(subId).first { it.status == OccurrenceStatus.PENDING.name }
        val entryId = subRepo.confirmOccurrence(occurrence.id, account, null, occurrence.dueDateEpochDay, "Paid")
        val ledger = txRepo.getAllEntries()
        assertEquals(1, ledger.count { it.kind.name == "EXPENSE" })
        assertEquals(-49_900L, ledger.first().amount.paise)
        assertEquals(950_100L, balance(account).paise)
        expectFailure { subRepo.confirmOccurrence(occurrence.id, account, null, occurrence.dueDateEpochDay, null) }
        assertEquals(1, txRepo.getAllEntries().count { it.kind.name == "EXPENSE" })
        // skip another pending occurrence does not create ledger entries
        val pending2 = db.subscriptionDao().getOccurrences(subId).firstOrNull { it.status == OccurrenceStatus.PENDING.name }
        if (pending2 != null) {
            subRepo.skipOccurrence(pending2.id)
            assertEquals(1, txRepo.getAllEntries().count { it.kind.name == "EXPENSE" })
        }
        // delete blocked once confirmed history exists
        expectFailure { subRepo.deleteSubscription(subId) }
    }

    @Test
    fun customBillingIntervalGeneratesDeterministicDates(): Unit = runBlocking {
        val account = createAccount("Main", Money(1_000_000))
        val start = LocalDate.now().toEpochDay()
        val subId = subRepo.createSubscription(
            Subscription(
                id = 0, name = "Every 10 days", provider = null, amount = Money(10_000),
                billingCycle = BillingCycle.CUSTOM, intervalUnit = IntervalUnit.DAY, intervalCount = 10,
                startDateEpochDay = start, categoryId = otherExpenseId, accountId = account,
                instrumentId = null, status = SubscriptionStatus.ACTIVE, reminderDaysBefore = 1,
                autoRenew = true, trialEndDateEpochDay = null, notes = null, createdAt = 0, archivedAt = null,
            ),
        )
        val occurrences = db.subscriptionDao().getOccurrences(subId)
        assertTrue(occurrences.isNotEmpty())
        val firstDate = LocalDate.ofEpochDay(occurrences.first().dueDateEpochDay)
        assertEquals(LocalDate.ofEpochDay(start), firstDate)
        if (occurrences.size > 1) {
            val secondDate = LocalDate.ofEpochDay(occurrences[1].dueDateEpochDay)
            assertEquals(firstDate.plusDays(10), secondDate)
        }
        // delete without confirmed occurrences allowed, and pending occurrences removed
        subRepo.deleteSubscription(subId)
        assertNull(db.subscriptionDao().getById(subId))
    }

    @Test
    fun loansAreSeparatedFromIncomeExpense(): Unit = runBlocking {
        val account = createAccount("Main", Money(1_000_000))
        val loanId = loanRepo.createLoan(
            "Alice", LoanDirection.BORROWED, Money(200_000), account, 100, 500, 1200, "Personal loan",
        )
        assertEquals(1_200_000L, balance(account).paise)
        var summary = loanRepo.observeSummary(loanId).first()!!
        assertEquals(Money(200_000), summary.outstanding)
        val entries = txRepo.getAllEntries()
        assertEquals(Money(0), ReportingCalculator.incomeTotal(entries, 0, 1000))
        assertEquals(Money(0), ReportingCalculator.netSpending(entries, 0, 1000))
        loanRepo.recordRepayment(loanId, account, Money(50_000), Money(5_000), 110, "EMI")
        assertEquals(1_145_000L, balance(account).paise)
        summary = loanRepo.observeSummary(loanId).first()!!
        assertEquals(Money(150_000), summary.outstanding)
        assertEquals(Money(5_000), summary.repaidInterest)
        assertEquals(Money(0), ReportingCalculator.netSpending(txRepo.getAllEntries(), 0, 1000))
        expectFailure { loanRepo.recordRepayment(loanId, account, Money(200_000), Money(0), 111, null) }
        loanRepo.recordRepayment(loanId, account, Money(150_000), Money(0), 112, null)
        summary = loanRepo.observeSummary(loanId).first()!!
        assertEquals(Money(0), summary.outstanding)
        assertEquals(LoanStatus.CLOSED, summary.loan.status)
        expectFailure { loanRepo.recordRepayment(loanId, account, Money(1), Money(0), 113, null) }
        // lent loan is not spending
        val lentAccount = createAccount("Lend account", Money(500_000))
        val lentId = loanRepo.createLoan("Bob", LoanDirection.LENT, Money(100_000), lentAccount, 100, 600, null, null)
        assertEquals(400_000L, balance(lentAccount).paise)
        assertEquals(Money(0), ReportingCalculator.netSpending(txRepo.getAllEntries(), 0, 1000))
        loanRepo.recordRepayment(lentId, lentAccount, Money(40_000), Money(2_000), 120, null)
        assertEquals(442_000L, balance(lentAccount).paise)
        assertEquals(Money(60_000), loanRepo.observeSummary(lentId).first()!!.outstanding)
    }

    @Test
    fun accountArchiveAndSafeDeletion(): Unit = runBlocking {
        val empty = createAccount("Empty", Money(0))
        accountRepo.archive(empty)
        assertTrue(accountRepo.observeActive().first().none { it.id == empty })
        assertTrue(accountRepo.observeAll().first().any { it.id == empty })
        accountRepo.delete(empty)
        assertNull(accountRepo.getById(empty))

        val used = createAccount("Used", Money(100_000))
        txRepo.recordExpense(used, Money(10_000), 10, diningId, "Lunch", null, null)
        expectFailure { accountRepo.delete(used) }
        accountRepo.adjustBalance(used, Money(95_000), 11, "Reconcile")
        assertEquals(95_000L, balance(used).paise)
        expectFailure { accountRepo.adjustBalance(used, Money(95_000), 12, "No change") }
        expectFailure { accountRepo.adjustBalance(used, Money(90_000), 12, " ") }
        val adjustment = txRepo.getAllEntries().first { it.kind.name == "ADJUSTMENT" }
        assertEquals(5_000L, adjustment.amount.paise)
        assertEquals(Money(10_000), ReportingCalculator.netSpending(txRepo.getAllEntries(), 0, 1000))
    }

    @Test
    fun paymentInstrumentDoesNotCreateBalance(): Unit = runBlocking {
        val account = createAccount("Main", Money(100_000))
        val instrumentId = instrumentRepo.create("Visa", com.monolith.finance.domain.model.InstrumentType.CREDIT_CARD, account, "4821", "Visa", null)
        assertEquals(100_000L, balance(account).paise)
        val summary = accountRepo.observeSummary(account).first()!!
        assertEquals(1, summary.instrumentCount)
        assertEquals(100_000L, summary.balance.paise)
        txRepo.recordExpense(account, Money(10_000), 10, diningId, "Card spend", null, instrumentId)
        assertEquals(90_000L, balance(account).paise)
        // instrument still isolated; deleting referenced instrument blocked
        expectFailure { instrumentRepo.delete(instrumentId) }
    }

    @Test
    fun importPreviewImportAndReverse(): Unit = runBlocking {
        val account = createAccount("Main", Money(500_000))
        val csv = """
            Date,Description,Amount,Category
            2026-12-01,Blue Bottle Coffee,-340.50,Dining
            2026-12-02,Studio Retainer,42000,Freelance
            2026-12-01,Blue Bottle Coffee,-340.50,Dining
        """.trimIndent()
        val preview = importRepo.parseCsv(csv, account)
        assertEquals(3, preview.size)
        assertFalse(preview[0].duplicate)
        assertTrue(preview[2].duplicate)
        assertEquals(2, preview.count { it.error == null && !it.duplicate })
        val importId = importRepo.importRows(preview, "statement.csv", "Bank statement", account, "hash")
        val entries = txRepo.getAllEntries()
        assertEquals(2, entries.size)
        assertEquals(Money(34_050), ReportingCalculator.netSpending(entries, 0, 100000))
        val record = importRepo.getImport(importId)!!
        assertEquals(ImportStatus.COMPLETED, record.status)
        assertEquals(2, record.importedCount)
        assertEquals(1, record.skippedCount)
        // re-parsing marks existing rows duplicates
        val again = importRepo.parseCsv(csv, account)
        assertTrue(again[0].duplicate)
        expectFailure { importRepo.importRows(again, "statement.csv", null, account, "hash") }
        // reverse removes imported entries and preserves import record
        importRepo.reverseImport(importId)
        assertEquals(0, txRepo.getAllEntries().size)
        assertEquals(ImportStatus.REVERSED, importRepo.getImport(importId)!!.status)
        expectFailure { importRepo.reverseImport(importId) }
    }

    @Test
    fun importIsAtomicWhenOverdrawing(): Unit = runBlocking {
        val account = createAccount("Tiny", Money(10_000))
        val csv = "Date,Description,Amount,Category\n2026-12-01,Big spend,-200.00,Other\n"
        val preview = importRepo.parseCsv(csv, account)
        expectFailure { importRepo.importRows(preview, "big.csv", null, account, "h") }
        assertEquals(0, txRepo.getAllEntries().size)
        assertEquals(0, db.importDao().getAll().size)
        assertEquals(10_000L, balance(account).paise)
    }

    @Test
    fun backupAndRestoreAreEncryptedValidatedAndPreserveExistingOnFailure(): Unit = runBlocking {
        val account = createAccount("Main", Money(250_000))
        val expenseId = txRepo.recordExpense(account, Money(15_000), 10, diningId, "Lunch", null, null)
        val stored = store.save(ByteArrayInputStream("receipt-bytes".toByteArray()), "png")
        db.attachmentDao().insert(
            AttachmentEntity(
                localFilePath = stored.relativePath, mimeType = "image/png", sha256 = stored.sha256,
                sizeBytes = stored.sizeBytes, createdAt = 1, originalFileName = "receipt.png",
                linkedEntryId = expenseId, linkedImportId = null,
            ),
        )
        val backupBytes = backupRepo.createBackupBytes("secret-pass".toCharArray())
        // mutate live data
        val extra = createAccount("Extra", Money(999_999))
        txRepo.recordExpense(extra, Money(1_000), 50, diningId, "Extra spend", null, null)
        assertEquals(2, db.accountDao().getAll().size)

        // wrong passphrase preserves existing data
        expectFailure { backupRepo.restoreBackupBytes(backupBytes, "wrong-pass".toCharArray()) }
        assertEquals(2, db.accountDao().getAll().size)

        // unsupported schema payload fails and preserves existing data
        val badPayload = com.monolith.finance.core.backup.BackupPayload(
            ledgerEntries = listOf(
                com.monolith.finance.data.local.entity.LedgerEntryEntity(
                    id = 1, accountId = 999, kind = "EXPENSE", amountPaise = -100,
                    dateEpochDay = 1, createdAt = 1, categoryId = null, groupId = null, loanId = null,
                    refundOfEntryId = null, instrumentId = null, importId = null, description = null, note = null,
                ),
            ),
        )
        val invalidBytes = com.monolith.finance.core.backup.BackupCodec.encode(
            badPayload, "secret-pass".toCharArray(), "1.0", createdAt = 1L,
        )
        expectFailure { backupRepo.restoreBackupBytes(invalidBytes, "secret-pass".toCharArray()) }
        assertEquals(2, db.accountDao().getAll().size)

        // valid restore replaces live data and restores attachment bytes
        backupRepo.restoreBackupBytes(backupBytes, "secret-pass".toCharArray())
        val restoredAccounts = db.accountDao().getAll()
        assertEquals(1, restoredAccounts.size)
        assertEquals("Main", restoredAccounts.first().name)
        assertEquals(235_000L, balance(account).paise)
        assertEquals(1, txRepo.getAllEntries().size)
        val restoredAttachment = db.attachmentDao().getAll().first()
        assertEquals("receipt.png", restoredAttachment.originalFileName)
        assertTrue(store.exists(restoredAttachment.localFilePath))
        assertTrue("receipt-bytes".toByteArray().contentEquals(store.readBytes(restoredAttachment.localFilePath)))
        // cleanup orphans after restore
        backupRepo.cleanupOrphanedAttachments()
        assertTrue(store.exists(restoredAttachment.localFilePath))
    }

    @Test
    fun deletingTransferGroupRemovesPairButNotWhenGoalFunded(): Unit = runBlocking {
        val a = createAccount("A", Money(100_000))
        val b = createAccount("B", Money(0))
        val transfer = txRepo.recordTransfer(a, b, Money(20_000), 10, "Move", null)
        assertEquals(2, txRepo.getGroupEntries(transfer.groupId).size)
        txRepo.deleteTransferGroup(transfer.groupId)
        assertEquals(0, txRepo.getGroupEntries(transfer.groupId).size)
        assertEquals(100_000L, balance(a).paise)
        assertEquals(0L, balance(b).paise)

        val goalId = goalRepo.createGoal(GoalType.SAVINGS, "Goal", Money(50_000), 10, null, null, b, null)
        goalRepo.addContribution(goalId, Money(10_000), a, 11, null)
        val funding = db.goalDao().getFunding(goalId).first()
        expectFailure { txRepo.deleteTransferGroup(funding.transferGroupId) }
    }
}
