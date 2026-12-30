package com.monolith.finance.domain.repository

import android.net.Uri
import com.monolith.finance.core.money.Money
import com.monolith.finance.domain.model.Account
import com.monolith.finance.domain.model.AccountSummary
import com.monolith.finance.domain.model.AccountType
import com.monolith.finance.domain.model.AppSettings
import com.monolith.finance.domain.model.Attachment
import com.monolith.finance.domain.model.Category
import com.monolith.finance.domain.model.CategoryKind
import com.monolith.finance.domain.model.EntryKind
import com.monolith.finance.domain.model.Goal
import com.monolith.finance.domain.model.GoalFundingEntry
import com.monolith.finance.domain.model.GoalStatus
import com.monolith.finance.domain.model.GoalSummary
import com.monolith.finance.domain.model.GoalTrackingEntry
import com.monolith.finance.domain.model.GoalType
import com.monolith.finance.domain.model.ImportPreviewRow
import com.monolith.finance.domain.model.ImportRecord
import com.monolith.finance.domain.model.InstrumentType
import com.monolith.finance.domain.model.LedgerEntry
import com.monolith.finance.domain.model.LedgerEntryDetail
import com.monolith.finance.domain.model.Loan
import com.monolith.finance.domain.model.LoanDirection
import com.monolith.finance.domain.model.LoanSummary
import com.monolith.finance.domain.model.PaymentInstrument
import com.monolith.finance.domain.model.Subscription
import com.monolith.finance.domain.model.SubscriptionOccurrence
import com.monolith.finance.domain.model.SubscriptionStatus
import com.monolith.finance.domain.model.SubscriptionSummary
import com.monolith.finance.domain.model.TransferGroup
import com.monolith.finance.domain.model.TransferRecord
import kotlinx.coroutines.flow.Flow

interface AccountRepository {
    fun observeAll(): Flow<List<Account>>
    fun observeActive(): Flow<List<Account>>
    fun observeSummaries(): Flow<List<AccountSummary>>
    fun observeSummary(accountId: Long): Flow<AccountSummary?>
    fun observeById(accountId: Long): Flow<Account?>
    suspend fun getById(accountId: Long): Account?
    suspend fun create(
        name: String,
        institution: String,
        type: AccountType,
        openingBalance: Money,
        last4: String?,
        creditLimit: Money?,
        dueDateEpochDay: Long?,
    ): Long
    suspend fun update(account: Account)
    suspend fun adjustBalance(accountId: Long, newBalance: Money, dateEpochDay: Long, note: String)
    suspend fun archive(accountId: Long)
    suspend fun unarchive(accountId: Long)
    suspend fun delete(accountId: Long)
}

interface CategoryRepository {
    fun observeAll(): Flow<List<Category>>
    fun observeActive(): Flow<List<Category>>
    suspend fun getById(categoryId: Long): Category?
    suspend fun create(name: String, kind: CategoryKind): Long
    suspend fun update(category: Category)
    suspend fun archive(categoryId: Long)
    suspend fun delete(categoryId: Long)
}

interface TransactionRepository {
    fun observeAllDetailed(): Flow<List<LedgerEntryDetail>>
    fun observeByAccountDetailed(accountId: Long): Flow<List<LedgerEntryDetail>>
    fun observeEntryDetail(entryId: Long): Flow<LedgerEntryDetail?>
    fun observeAllEntries(): Flow<List<LedgerEntry>>
    fun observeEntriesByLoan(loanId: Long): Flow<List<LedgerEntry>>
    fun observeEntriesByImport(importId: Long): Flow<List<LedgerEntry>>
    fun observeTransferGroups(): Flow<List<TransferGroup>>
    suspend fun getEntry(entryId: Long): LedgerEntry?
    suspend fun getEntriesInRange(fromEpochDay: Long, toEpochDay: Long): List<LedgerEntry>
    suspend fun getAllEntries(): List<LedgerEntry>
    suspend fun getGroupEntries(groupId: String): List<LedgerEntry>
    suspend fun getTransferGroup(groupId: String): TransferGroup?

    suspend fun recordIncome(
        accountId: Long,
        amount: Money,
        dateEpochDay: Long,
        categoryId: Long,
        description: String?,
        note: String?,
        instrumentId: Long?,
        importId: Long? = null,
    ): Long

    suspend fun recordExpense(
        accountId: Long,
        amount: Money,
        dateEpochDay: Long,
        categoryId: Long,
        description: String?,
        note: String?,
        instrumentId: Long?,
        importId: Long? = null,
    ): Long

    suspend fun recordRefund(
        originalEntryId: Long,
        amount: Money,
        accountId: Long?,
        dateEpochDay: Long,
        note: String?,
        instrumentId: Long? = null,
        importId: Long? = null,
    ): Long

    suspend fun recordAdjustment(
        accountId: Long,
        delta: Money,
        dateEpochDay: Long,
        note: String,
    ): Long

    suspend fun recordTransfer(
        fromAccountId: Long,
        toAccountId: Long,
        amount: Money,
        dateEpochDay: Long,
        note: String?,
        goalId: Long? = null,
    ): TransferRecord

    suspend fun updateSimpleEntry(
        entryId: Long,
        accountId: Long,
        kind: EntryKind,
        amountSigned: Money,
        dateEpochDay: Long,
        categoryId: Long?,
        description: String?,
        note: String?,
        instrumentId: Long?,
    )

    suspend fun duplicateEntry(entryId: Long): Long
    suspend fun deleteEntry(entryId: Long)
    suspend fun deleteTransferGroup(groupId: String)
    suspend fun setEntryNote(entryId: Long, note: String?)
}

interface GoalRepository {
    fun observeSummaries(): Flow<List<GoalSummary>>
    fun observeSummary(goalId: Long): Flow<GoalSummary?>
    fun observeGoal(goalId: Long): Flow<Goal?>
    fun observeTracking(goalId: Long): Flow<List<GoalTrackingEntry>>
    fun observeFunding(goalId: Long): Flow<List<GoalFundingEntry>>
    suspend fun getGoal(goalId: Long): Goal?
    suspend fun createGoal(
        type: GoalType,
        name: String,
        target: Money,
        startDateEpochDay: Long,
        endDateEpochDay: Long?,
        categoryId: Long?,
        linkedAccountId: Long?,
        description: String?,
    ): Long
    suspend fun updateGoal(goal: Goal)
    suspend fun addContribution(
        goalId: Long,
        amount: Money,
        sourceAccountId: Long?,
        dateEpochDay: Long,
        note: String?,
    )
    suspend fun releaseFunds(
        goalId: Long,
        amount: Money,
        destinationAccountId: Long?,
        dateEpochDay: Long,
        note: String?,
    )
    suspend fun archiveGoal(goalId: Long)
    suspend fun unarchiveGoal(goalId: Long)
    suspend fun deleteGoal(goalId: Long)
}

interface LoanRepository {
    fun observeSummaries(): Flow<List<LoanSummary>>
    fun observeSummary(loanId: Long): Flow<LoanSummary?>
    fun observeLoan(loanId: Long): Flow<Loan?>
    fun observeLoanEntries(loanId: Long): Flow<List<LedgerEntry>>
    suspend fun getLoan(loanId: Long): Loan?
    suspend fun createLoan(
        personName: String,
        direction: LoanDirection,
        principal: Money,
        accountId: Long,
        startDateEpochDay: Long,
        dueDateEpochDay: Long?,
        interestRateBps: Int?,
        notes: String?,
    ): Long
    suspend fun recordRepayment(
        loanId: Long,
        accountId: Long,
        principal: Money,
        interest: Money,
        dateEpochDay: Long,
        note: String?,
    ): Long
    suspend fun updateLoan(loan: Loan)
    suspend fun archiveLoan(loanId: Long)
    suspend fun deleteLoan(loanId: Long)
}

interface SubscriptionRepository {
    fun observeAll(): Flow<List<Subscription>>
    fun observeSummaries(): Flow<List<SubscriptionSummary>>
    fun observeSummary(subscriptionId: Long): Flow<SubscriptionSummary?>
    fun observeSubscription(subscriptionId: Long): Flow<Subscription?>
    fun observeOccurrences(subscriptionId: Long): Flow<List<SubscriptionOccurrence>>
    fun observeAllOccurrences(): Flow<List<SubscriptionOccurrence>>
    suspend fun getSubscription(subscriptionId: Long): Subscription?
    suspend fun getOccurrence(occurrenceId: Long): SubscriptionOccurrence?
    suspend fun ensureOccurrences()
    suspend fun createSubscription(subscription: Subscription): Long
    suspend fun updateSubscription(subscription: Subscription)
    suspend fun setStatus(subscriptionId: Long, status: SubscriptionStatus)
    suspend fun archiveSubscription(subscriptionId: Long)
    suspend fun deleteSubscription(subscriptionId: Long)
    suspend fun confirmOccurrence(
        occurrenceId: Long,
        accountId: Long,
        instrumentId: Long?,
        dateEpochDay: Long,
        note: String?,
    ): Long
    suspend fun skipOccurrence(occurrenceId: Long)
}

interface InstrumentRepository {
    fun observeAll(): Flow<List<PaymentInstrument>>
    fun observeActive(): Flow<List<PaymentInstrument>>
    fun observeByAccount(accountId: Long): Flow<List<PaymentInstrument>>
    suspend fun getById(id: Long): PaymentInstrument?
    suspend fun create(
        name: String,
        type: InstrumentType,
        linkedAccountId: Long,
        last4: String?,
        network: String?,
        notes: String?,
    ): Long
    suspend fun update(instrument: PaymentInstrument)
    suspend fun archive(id: Long)
    suspend fun delete(id: Long)
}

interface AttachmentRepository {
    fun observeAll(): Flow<List<Attachment>>
    fun observeByEntry(entryId: Long): Flow<List<Attachment>>
    fun observeByImport(importId: Long): Flow<List<Attachment>>
    suspend fun getById(id: Long): Attachment?
    suspend fun saveFromUri(
        uri: Uri,
        originalFileName: String?,
        mimeType: String?,
        linkedEntryId: Long?,
        linkedImportId: Long?,
    ): Long
    suspend fun delete(id: Long)
    suspend fun cleanupOrphans()
}

interface ImportRepository {
    fun observeImports(): Flow<List<ImportRecord>>
    suspend fun getImport(importId: Long): ImportRecord?
    suspend fun parseCsv(content: String, accountId: Long): List<ImportPreviewRow>
    suspend fun importRows(
        rows: List<ImportPreviewRow>,
        fileName: String,
        sourceType: String?,
        accountId: Long,
        fileHash: String?,
    ): Long
    suspend fun reverseImport(importId: Long)
}

interface SettingsRepository {
    val settings: Flow<AppSettings>
    suspend fun setHideBalances(hide: Boolean)
    suspend fun setDefaultAccount(accountId: Long?)
    suspend fun setDefaultTransactionType(type: String)
}
