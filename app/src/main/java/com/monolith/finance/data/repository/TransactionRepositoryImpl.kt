package com.monolith.finance.data.repository

import androidx.room.withTransaction
import com.monolith.finance.core.money.Money
import com.monolith.finance.data.local.MonolithDatabase
import com.monolith.finance.data.local.dao.AccountDao
import com.monolith.finance.data.local.dao.AttachmentDao
import com.monolith.finance.data.local.dao.CategoryDao
import com.monolith.finance.data.local.dao.GoalDao
import com.monolith.finance.data.local.dao.LedgerDao
import com.monolith.finance.data.local.dao.SubscriptionDao
import com.monolith.finance.data.local.dao.TransferGroupDao
import com.monolith.finance.data.local.entity.GoalFundingEntryEntity
import com.monolith.finance.data.local.entity.LedgerEntryEntity
import com.monolith.finance.data.local.entity.LedgerEntryDetailRow
import com.monolith.finance.data.local.entity.TransferGroupEntity
import com.monolith.finance.data.mapper.toDomain
import com.monolith.finance.domain.model.DomainException
import com.monolith.finance.domain.model.EntryKind
import com.monolith.finance.domain.model.GoalType
import com.monolith.finance.domain.model.LedgerEntry
import com.monolith.finance.domain.model.LedgerEntryDetail
import com.monolith.finance.domain.model.TransferGroup
import com.monolith.finance.domain.model.TransferRecord
import com.monolith.finance.domain.repository.TransactionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TransactionRepositoryImpl @Inject constructor(
    private val database: MonolithDatabase,
    private val accountDao: AccountDao,
    private val categoryDao: CategoryDao,
    private val ledgerDao: LedgerDao,
    private val transferGroupDao: TransferGroupDao,
    private val goalDao: GoalDao,
    private val subscriptionDao: SubscriptionDao,
    private val attachmentDao: AttachmentDao,
) : TransactionRepository {

    override fun observeAllDetailed(): Flow<List<LedgerEntryDetail>> =
        ledgerDao.observeAllDetailed().map { rows -> rows.map { it.toDomain() } }

    override fun observeByAccountDetailed(accountId: Long): Flow<List<LedgerEntryDetail>> =
        ledgerDao.observeByAccountDetailed(accountId).map { rows -> rows.map { it.toDomain() } }

    override fun observeEntryDetail(entryId: Long): Flow<LedgerEntryDetail?> =
        ledgerDao.observeDetailById(entryId).map { it?.toDomain() }

    override fun observeAllEntries(): Flow<List<LedgerEntry>> =
        ledgerDao.observeAll().map { list -> list.map { it.toDomain() } }

    override fun observeEntriesByLoan(loanId: Long): Flow<List<LedgerEntry>> =
        ledgerDao.observeByLoanId(loanId).map { list -> list.map { it.toDomain() } }

    override fun observeEntriesByImport(importId: Long): Flow<List<LedgerEntry>> =
        ledgerDao.observeByImportId(importId).map { list -> list.map { it.toDomain() } }

    override fun observeTransferGroups(): Flow<List<TransferGroup>> =
        transferGroupDao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun getEntry(entryId: Long): LedgerEntry? = ledgerDao.getById(entryId)?.toDomain()

    override suspend fun getEntriesInRange(fromEpochDay: Long, toEpochDay: Long): List<LedgerEntry> =
        ledgerDao.getInRange(fromEpochDay, toEpochDay).map { it.toDomain() }

    override suspend fun getAllEntries(): List<LedgerEntry> = ledgerDao.getAll().map { it.toDomain() }

    override suspend fun getGroupEntries(groupId: String): List<LedgerEntry> =
        ledgerDao.getByGroupId(groupId).map { it.toDomain() }

    override suspend fun getTransferGroup(groupId: String): TransferGroup? =
        transferGroupDao.getById(groupId)?.toDomain()

    private suspend fun activeAccount(accountId: Long): com.monolith.finance.data.local.entity.AccountEntity {
        val account = accountDao.getById(accountId) ?: throw DomainException("Account not found")
        if (account.archivedAt != null) throw DomainException("Archived accounts cannot be used for new entries")
        return account
    }

    private suspend fun requireCategory(categoryId: Long?, kind: EntryKind) {
        if (categoryId == null) throw DomainException("A category is required")
        val category = categoryDao.getById(categoryId) ?: throw DomainException("Category not found")
        if (category.archivedAt != null) throw DomainException("This category is archived")
        val expected = if (kind == EntryKind.INCOME) "INCOME" else "EXPENSE"
        if (category.kind != expected) throw DomainException("Category does not match transaction type")
    }

    private suspend fun checkAvailable(
        accountId: Long,
        hypotheticalBalanceDeltaPaise: Long,
        hypotheticalEarmarkDeltaPaise: Long = 0L,
    ) {
        val balance = accountDao.balancePaise(accountId) ?: throw DomainException("Account not found")
        val earmarked = goalDao.totalEarmarkedForAccountPaise(accountId)
        val newBalance = balance + hypotheticalBalanceDeltaPaise
        val newEarmarked = earmarked + hypotheticalEarmarkDeltaPaise
        if (newEarmarked < 0L) throw DomainException("Goal funding cannot become negative")
        if (newBalance < newEarmarked) {
            throw DomainException("Insufficient unallocated balance in this account (goal funds are earmarked)")
        }
    }

    override suspend fun recordIncome(
        accountId: Long,
        amount: Money,
        dateEpochDay: Long,
        categoryId: Long,
        description: String?,
        note: String?,
        instrumentId: Long?,
        importId: Long?,
    ): Long {
        if (!amount.isPositive) throw DomainException("Amount must be greater than zero")
        return database.withTransaction {
            activeAccount(accountId)
            requireCategory(categoryId, EntryKind.INCOME)
            checkAvailable(accountId, amount.paise)
            ledgerDao.insert(
                LedgerEntryEntity(
                    accountId = accountId,
                    kind = EntryKind.INCOME.name,
                    amountPaise = amount.paise,
                    dateEpochDay = dateEpochDay,
                    createdAt = System.currentTimeMillis(),
                    categoryId = categoryId,
                    groupId = null,
                    loanId = null,
                    refundOfEntryId = null,
                    instrumentId = instrumentId,
                    importId = importId,
                    description = description?.trim()?.takeIf { it.isNotEmpty() },
                    note = note?.trim()?.takeIf { it.isNotEmpty() },
                ),
            )
        }
    }

    override suspend fun recordExpense(
        accountId: Long,
        amount: Money,
        dateEpochDay: Long,
        categoryId: Long,
        description: String?,
        note: String?,
        instrumentId: Long?,
        importId: Long?,
    ): Long {
        if (!amount.isPositive) throw DomainException("Amount must be greater than zero")
        return database.withTransaction {
            activeAccount(accountId)
            requireCategory(categoryId, EntryKind.EXPENSE)
            checkAvailable(accountId, -amount.paise)
            ledgerDao.insert(
                LedgerEntryEntity(
                    accountId = accountId,
                    kind = EntryKind.EXPENSE.name,
                    amountPaise = -amount.paise,
                    dateEpochDay = dateEpochDay,
                    createdAt = System.currentTimeMillis(),
                    categoryId = categoryId,
                    groupId = null,
                    loanId = null,
                    refundOfEntryId = null,
                    instrumentId = instrumentId,
                    importId = importId,
                    description = description?.trim()?.takeIf { it.isNotEmpty() },
                    note = note?.trim()?.takeIf { it.isNotEmpty() },
                ),
            )
        }
    }

    override suspend fun recordRefund(
        originalEntryId: Long,
        amount: Money,
        accountId: Long?,
        dateEpochDay: Long,
        note: String?,
        instrumentId: Long?,
        importId: Long?,
    ): Long {
        if (!amount.isPositive) throw DomainException("Refund amount must be greater than zero")
        return database.withTransaction {
            val original = ledgerDao.getById(originalEntryId) ?: throw DomainException("Original expense not found")
            if (original.kind != EntryKind.EXPENSE.name) throw DomainException("Refunds can only be linked to an expense")
            val originalMagnitude = -original.amountPaise
            val alreadyRefunded = ledgerDao.refundedPaise(originalEntryId)
            val remaining = originalMagnitude - alreadyRefunded
            if (amount.paise > remaining) {
                throw DomainException("Refund exceeds the remaining refundable amount")
            }
            val targetAccountId = accountId ?: original.accountId
            activeAccount(targetAccountId)
            checkAvailable(targetAccountId, amount.paise)
            ledgerDao.insert(
                LedgerEntryEntity(
                    accountId = targetAccountId,
                    kind = EntryKind.REFUND.name,
                    amountPaise = amount.paise,
                    dateEpochDay = dateEpochDay,
                    createdAt = System.currentTimeMillis(),
                    categoryId = null,
                    groupId = null,
                    loanId = null,
                    refundOfEntryId = originalEntryId,
                    instrumentId = instrumentId,
                    importId = importId,
                    description = original.description ?: "Refund",
                    note = note?.trim()?.takeIf { it.isNotEmpty() },
                ),
            )
        }
    }

    override suspend fun recordAdjustment(
        accountId: Long,
        delta: Money,
        dateEpochDay: Long,
        note: String,
    ): Long {
        if (delta.isZero) throw DomainException("Adjustment amount cannot be zero")
        val cleanNote = note.trim()
        if (cleanNote.isEmpty()) throw DomainException("An audit note is required for adjustments")
        return database.withTransaction {
            activeAccount(accountId)
            checkAvailable(accountId, delta.paise)
            ledgerDao.insert(
                LedgerEntryEntity(
                    accountId = accountId,
                    kind = EntryKind.ADJUSTMENT.name,
                    amountPaise = delta.paise,
                    dateEpochDay = dateEpochDay,
                    createdAt = System.currentTimeMillis(),
                    categoryId = null,
                    groupId = null,
                    loanId = null,
                    refundOfEntryId = null,
                    instrumentId = null,
                    importId = null,
                    description = "Balance adjustment",
                    note = cleanNote,
                ),
            )
        }
    }

    override suspend fun recordTransfer(
        fromAccountId: Long,
        toAccountId: Long,
        amount: Money,
        dateEpochDay: Long,
        note: String?,
        goalId: Long?,
    ): TransferRecord {
        if (!amount.isPositive) throw DomainException("Transfer amount must be greater than zero")
        if (fromAccountId == toAccountId) throw DomainException("Choose two different accounts for a transfer")
        val groupId = UUID.randomUUID().toString()
        val createdAt = System.currentTimeMillis()
        val cleanNote = note?.trim()?.takeIf { it.isNotEmpty() }
        database.withTransaction {
            activeAccount(fromAccountId)
            activeAccount(toAccountId)

            var fundingDelta = 0L
            var fundingAccountId: Long? = null
            var fundingLedgerKind: EntryKind? = null
            if (goalId != null) {
                val goal = goalDao.getGoalById(goalId) ?: throw DomainException("Goal not found")
                if (goal.type != GoalType.SAVINGS.name) throw DomainException("Only savings goals can be funded with transfers")
                val linked = goal.linkedAccountId ?: throw DomainException("This savings goal is not linked to an account")
                when (linked) {
                    toAccountId -> {
                        fundingDelta = amount.paise
                        fundingAccountId = toAccountId
                        fundingLedgerKind = EntryKind.TRANSFER_IN
                    }
                    fromAccountId -> {
                        fundingDelta = -amount.paise
                        fundingAccountId = fromAccountId
                        fundingLedgerKind = EntryKind.TRANSFER_OUT
                    }
                    else -> throw DomainException("The goal is not linked to either transfer account")
                }
                val funded = goalDao.fundingTotalPaise(goalId)
                if (funded + fundingDelta < 0L) {
                    throw DomainException("Cannot release more than the goal's currently funded amount")
                }
            }

            val fromEarmarkDelta = if (fundingAccountId == fromAccountId) fundingDelta else 0L
            val toEarmarkDelta = if (fundingAccountId == toAccountId) fundingDelta else 0L
            checkAvailable(fromAccountId, -amount.paise, fromEarmarkDelta)
            checkAvailable(toAccountId, amount.paise, toEarmarkDelta)

            transferGroupDao.insert(
                TransferGroupEntity(
                    id = groupId,
                    fromAccountId = fromAccountId,
                    toAccountId = toAccountId,
                    dateEpochDay = dateEpochDay,
                    note = cleanNote,
                    createdAt = createdAt,
                ),
            )
            val outId = ledgerDao.insert(
                LedgerEntryEntity(
                    accountId = fromAccountId,
                    kind = EntryKind.TRANSFER_OUT.name,
                    amountPaise = -amount.paise,
                    dateEpochDay = dateEpochDay,
                    createdAt = createdAt,
                    categoryId = null,
                    groupId = groupId,
                    loanId = null,
                    refundOfEntryId = null,
                    instrumentId = null,
                    importId = null,
                    description = null,
                    note = cleanNote,
                ),
            )
            val inId = ledgerDao.insert(
                LedgerEntryEntity(
                    accountId = toAccountId,
                    kind = EntryKind.TRANSFER_IN.name,
                    amountPaise = amount.paise,
                    dateEpochDay = dateEpochDay,
                    createdAt = createdAt,
                    categoryId = null,
                    groupId = groupId,
                    loanId = null,
                    refundOfEntryId = null,
                    instrumentId = null,
                    importId = null,
                    description = null,
                    note = cleanNote,
                ),
            )
            if (goalId != null && fundingAccountId != null && fundingLedgerKind != null) {
                val ledgerId = if (fundingLedgerKind == EntryKind.TRANSFER_IN) inId else outId
                goalDao.insertFunding(
                    GoalFundingEntryEntity(
                        goalId = goalId,
                        accountId = fundingAccountId,
                        transferGroupId = groupId,
                        ledgerEntryId = ledgerId,
                        deltaPaise = fundingDelta,
                        dateEpochDay = dateEpochDay,
                        note = cleanNote,
                        createdAt = createdAt,
                    ),
                )
            }
        }
        return TransferRecord(
            groupId = groupId,
            fromAccountId = fromAccountId,
            toAccountId = toAccountId,
            amount = amount,
            dateEpochDay = dateEpochDay,
            note = cleanNote,
            goalId = goalId,
        )
    }

    override suspend fun updateSimpleEntry(
        entryId: Long,
        accountId: Long,
        kind: EntryKind,
        amountSigned: Money,
        dateEpochDay: Long,
        categoryId: Long?,
        description: String?,
        note: String?,
        instrumentId: Long?,
    ) {
        if (!kind.isEditableSimple) throw DomainException("This entry type cannot be edited directly")
        when (kind) {
            EntryKind.INCOME -> if (!amountSigned.isPositive) throw DomainException("Income amount must be greater than zero")
            EntryKind.EXPENSE -> if (!amountSigned.isNegative) throw DomainException("Expense amount must be less than zero")
            EntryKind.ADJUSTMENT -> if (amountSigned.isZero) throw DomainException("Adjustment amount cannot be zero")
            else -> Unit
        }
        database.withTransaction {
            val existing = ledgerDao.getById(entryId) ?: throw DomainException("Transaction not found")
            val oldKind = EntryKind.entries.firstOrNull { it.name == existing.kind }
                ?: throw DomainException("Unsupported transaction type")
            if (!oldKind.isEditableSimple) throw DomainException("This transaction type cannot be edited directly")
            if (existing.groupId != null || existing.loanId != null || existing.refundOfEntryId != null) {
                throw DomainException("This transaction cannot be edited directly")
            }
            val targetAccount = accountDao.getById(accountId) ?: throw DomainException("Account not found")
            if (accountId != existing.accountId && targetAccount.archivedAt != null) {
                throw DomainException("Archived accounts cannot receive edits")
            }
            val resolvedCategoryId = when (kind) {
                EntryKind.INCOME -> {
                    requireCategory(categoryId, EntryKind.INCOME)
                    categoryId
                }
                EntryKind.EXPENSE -> {
                    requireCategory(categoryId, EntryKind.EXPENSE)
                    categoryId
                }
                else -> {
                    if (note.isNullOrBlank()) throw DomainException("An audit note is required for adjustments")
                    null
                }
            }
            val dependentRefunds = ledgerDao.dependentCount(entryId)
            if (dependentRefunds > 0) {
                if (kind != EntryKind.EXPENSE) {
                    throw DomainException("This entry has linked refunds and must remain an expense")
                }
                val refunded = ledgerDao.refundedPaise(entryId)
                if (-amountSigned.paise < refunded) {
                    throw DomainException("New expense amount is lower than already refunded amount")
                }
            }
            if (accountId == existing.accountId) {
                checkAvailable(accountId, amountSigned.paise - existing.amountPaise)
            } else {
                checkAvailable(existing.accountId, -existing.amountPaise)
                checkAvailable(accountId, amountSigned.paise)
            }
            ledgerDao.update(
                existing.copy(
                    accountId = accountId,
                    kind = kind.name,
                    amountPaise = amountSigned.paise,
                    dateEpochDay = dateEpochDay,
                    categoryId = resolvedCategoryId,
                    description = description?.trim()?.takeIf { it.isNotEmpty() },
                    note = note?.trim()?.takeIf { it.isNotEmpty() },
                    instrumentId = instrumentId,
                ),
            )
        }
    }

    override suspend fun duplicateEntry(entryId: Long): Long {
        return database.withTransaction {
            val existing = ledgerDao.getById(entryId) ?: throw DomainException("Transaction not found")
            val kind = EntryKind.entries.firstOrNull { it.name == existing.kind }
                ?: throw DomainException("Unsupported transaction type")
            if (kind != EntryKind.INCOME && kind != EntryKind.EXPENSE) {
                throw DomainException("Only income and expense entries can be duplicated")
            }
            accountDao.getById(existing.accountId) ?: throw DomainException("Account not found")
            checkAvailable(existing.accountId, if (kind == EntryKind.EXPENSE) existing.amountPaise else 0L)
            ledgerDao.insert(
                existing.copy(
                    id = 0L,
                    createdAt = System.currentTimeMillis(),
                    groupId = null,
                    loanId = null,
                    refundOfEntryId = null,
                    importId = null,
                    note = existing.note,
                ),
            )
        }
    }

    override suspend fun deleteEntry(entryId: Long) {
        database.withTransaction {
            val existing = ledgerDao.getById(entryId) ?: throw DomainException("Transaction not found")
            val kind = EntryKind.entries.firstOrNull { it.name == existing.kind }
                ?: throw DomainException("Unsupported transaction type")
            if (kind.isTransfer || kind.isLoan) {
                throw DomainException("Transfers and loan entries must be managed from their own records")
            }
            if (ledgerDao.dependentCount(entryId) > 0) {
                throw DomainException("Cannot delete an expense that has linked refunds")
            }
            if (goalDao.getFundingByLedgerEntry(entryId) != null) {
                throw DomainException("Cannot delete a transfer that funds a goal; release the funding instead")
            }
            if (subscriptionDao.countByConfirmedEntry(entryId) > 0) {
                throw DomainException("Cannot delete a confirmed subscription payment; its history must be preserved")
            }
            if (attachmentDao.countByEntry(entryId) > 0) {
                throw DomainException("Remove linked attachments before deleting this transaction")
            }
            checkAvailable(existing.accountId, -existing.amountPaise)
            ledgerDao.deleteById(entryId)
        }
    }

    override suspend fun deleteTransferGroup(groupId: String) {
        database.withTransaction {
            val group = transferGroupDao.getById(groupId) ?: throw DomainException("Transfer not found")
            val entries = ledgerDao.getByGroupId(groupId)
            if (entries.isEmpty()) throw DomainException("Transfer entries not found")
            entries.forEach { entry ->
                if (goalDao.getFundingByLedgerEntry(entry.id) != null) {
                    throw DomainException("This transfer funds a goal; release the goal funding instead of deleting it")
                }
                if (attachmentDao.countByEntry(entry.id) > 0) {
                    throw DomainException("Remove linked attachments before deleting this transfer")
                }
            }
            entries.forEach { entry ->
                checkAvailable(entry.accountId, -entry.amountPaise)
            }
            entries.forEach { ledgerDao.deleteById(it.id) }
            transferGroupDao.deleteById(group.id)
        }
    }

    override suspend fun setEntryNote(entryId: Long, note: String?) {
        val existing = ledgerDao.getById(entryId) ?: throw DomainException("Transaction not found")
        ledgerDao.update(existing.copy(note = note?.trim()?.takeIf { it.isNotEmpty() }))
    }
}
