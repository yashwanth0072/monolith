package com.monolith.finance.data.repository

import androidx.room.withTransaction
import com.monolith.finance.core.money.Money
import com.monolith.finance.data.local.MonolithDatabase
import com.monolith.finance.data.local.dao.AccountDao
import com.monolith.finance.data.local.dao.GoalDao
import com.monolith.finance.data.local.dao.LedgerDao
import com.monolith.finance.data.local.entity.LedgerEntryEntity
import com.monolith.finance.data.mapper.toDomain
import com.monolith.finance.data.mapper.toEntity
import com.monolith.finance.domain.model.Account
import com.monolith.finance.domain.model.AccountSummary
import com.monolith.finance.domain.model.AccountType
import com.monolith.finance.domain.model.DomainException
import com.monolith.finance.domain.repository.AccountRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AccountRepositoryImpl @Inject constructor(
    private val accountDao: AccountDao,
    private val ledgerDao: LedgerDao,
    private val goalDao: GoalDao,
    private val database: MonolithDatabase,
) : AccountRepository {
    override fun observeAll(): Flow<List<Account>> = accountDao.observeAll().map { list -> list.map { it.toDomain() } }

    override fun observeActive(): Flow<List<Account>> = accountDao.observeActive().map { list -> list.map { it.toDomain() } }

    override fun observeSummaries(): Flow<List<AccountSummary>> =
        accountDao.observeSummaries().map { list -> list.map { it.toDomain() } }

    override fun observeSummary(accountId: Long): Flow<AccountSummary?> =
        accountDao.observeSummary(accountId).map { it?.toDomain() }

    override fun observeById(accountId: Long): Flow<Account?> =
        accountDao.observeById(accountId).map { it?.toDomain() }

    override suspend fun getById(accountId: Long): Account? = accountDao.getById(accountId)?.toDomain()

    override suspend fun create(
        name: String,
        institution: String,
        type: AccountType,
        openingBalance: Money,
        last4: String?,
        creditLimit: Money?,
        dueDateEpochDay: Long?,
    ): Long {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) throw DomainException("Account name is required")
        if (type == AccountType.CREDIT_CARD && creditLimit != null && creditLimit.isNegative) {
            throw DomainException("Credit limit cannot be negative")
        }
        val entity = Account(
            name = cleanName,
            institution = institution.trim(),
            type = type,
            openingBalance = openingBalance,
            last4 = last4?.trim()?.takeIf { it.isNotEmpty() },
            creditLimit = if (type == AccountType.CREDIT_CARD) creditLimit else null,
            dueDateEpochDay = if (type == AccountType.CREDIT_CARD) dueDateEpochDay else null,
            archivedAt = null,
            createdAt = System.currentTimeMillis(),
            sortOrder = 0,
        ).toEntity()
        return accountDao.insert(entity)
    }

    override suspend fun update(account: Account) {
        database.withTransaction {
            val existing = accountDao.getById(account.id) ?: throw DomainException("Account not found")
            if (account.name.isBlank()) throw DomainException("Account name is required")
            val currentBalance = accountDao.balancePaise(account.id)
                ?: throw DomainException("Account not found")
            val entriesSum = currentBalance - existing.openingBalancePaise
            val newBalance = entriesSum + account.openingBalance.paise
            val earmarked = goalDao.totalEarmarkedForAccountPaise(account.id)
            if (newBalance < earmarked) {
                throw DomainException("Opening balance cannot leave the account below earmarked goal funds")
            }
            val updated = account.copy(
                name = account.name.trim(),
                institution = account.institution.trim(),
                creditLimit = if (account.type == AccountType.CREDIT_CARD) account.creditLimit else null,
                dueDateEpochDay = if (account.type == AccountType.CREDIT_CARD) account.dueDateEpochDay else null,
                archivedAt = existing.archivedAt,
                createdAt = existing.createdAt,
            ).toEntity()
            accountDao.update(updated)
        }
    }

    override suspend fun adjustBalance(accountId: Long, newBalance: Money, dateEpochDay: Long, note: String) {
        val cleanNote = note.trim()
        if (cleanNote.isEmpty()) throw DomainException("An audit note is required for balance adjustments")
        database.withTransaction {
            val account = accountDao.getById(accountId) ?: throw DomainException("Account not found")
            if (account.archivedAt != null) throw DomainException("Archived accounts cannot be adjusted")
            val current = accountDao.balancePaise(accountId) ?: throw DomainException("Account not found")
            val delta = newBalance.paise - current
            if (delta == 0L) throw DomainException("New balance matches the current balance")
            val earmarked = goalDao.totalEarmarkedForAccountPaise(accountId)
            if (newBalance.paise < earmarked) {
                throw DomainException("New balance cannot be lower than earmarked goal funds")
            }
            ledgerDao.insert(
                LedgerEntryEntity(
                    accountId = accountId,
                    kind = com.monolith.finance.domain.model.EntryKind.ADJUSTMENT.name,
                    amountPaise = delta,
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

    override suspend fun archive(accountId: Long) {
        val existing = accountDao.getById(accountId) ?: throw DomainException("Account not found")
        accountDao.update(existing.copy(archivedAt = System.currentTimeMillis()))
    }

    override suspend fun unarchive(accountId: Long) {
        val existing = accountDao.getById(accountId) ?: throw DomainException("Account not found")
        accountDao.update(existing.copy(archivedAt = null))
    }

    override suspend fun delete(accountId: Long) {
        database.withTransaction {
            val existing = accountDao.getById(accountId) ?: throw DomainException("Account not found")
            val obstacles = mutableListOf<String>()
            if (accountDao.ledgerCount(accountId) > 0) obstacles.add("transactions")
            if (accountDao.instrumentCount(accountId) > 0) obstacles.add("payment instruments")
            if (accountDao.linkedGoalCount(accountId) > 0) obstacles.add("goals")
            if (accountDao.importCount(accountId) > 0) obstacles.add("import records")
            if (accountDao.subscriptionCount(accountId) > 0) obstacles.add("subscriptions")
            if (obstacles.isNotEmpty()) {
                throw DomainException("Cannot delete this account; it is referenced by ${obstacles.joinToString(", ")}. Archive it instead.")
            }
            accountDao.deleteById(existing.id)
        }
    }
}
