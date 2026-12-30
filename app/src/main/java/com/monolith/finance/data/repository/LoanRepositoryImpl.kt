package com.monolith.finance.data.repository

import androidx.room.withTransaction
import com.monolith.finance.core.money.Money
import com.monolith.finance.data.local.MonolithDatabase
import com.monolith.finance.data.local.dao.AccountDao
import com.monolith.finance.data.local.dao.GoalDao
import com.monolith.finance.data.local.dao.LedgerDao
import com.monolith.finance.data.local.dao.LoanDao
import com.monolith.finance.data.local.entity.LedgerEntryEntity
import com.monolith.finance.data.local.entity.LoanEntity
import com.monolith.finance.data.mapper.toDomain
import com.monolith.finance.domain.model.DomainException
import com.monolith.finance.domain.model.EntryKind
import com.monolith.finance.domain.model.LedgerEntry
import com.monolith.finance.domain.model.Loan
import com.monolith.finance.domain.model.LoanDirection
import com.monolith.finance.domain.model.LoanStatus
import com.monolith.finance.domain.model.LoanSummary
import com.monolith.finance.domain.repository.LoanRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LoanRepositoryImpl @Inject constructor(
    private val database: MonolithDatabase,
    private val loanDao: LoanDao,
    private val ledgerDao: LedgerDao,
    private val accountDao: AccountDao,
    private val goalDao: GoalDao,
) : LoanRepository {

    override fun observeSummaries(): Flow<List<LoanSummary>> =
        combine(loanDao.observeAll(), ledgerDao.observeAll()) { loans, entries ->
            loans.map { loanEntity ->
                val loan = loanEntity.toDomain()
                summaryFor(loan, entries.filter { it.loanId == loan.id }.map { it.toDomain() })
            }
        }

    override fun observeSummary(loanId: Long): Flow<LoanSummary?> =
        observeSummaries().map { list -> list.firstOrNull { it.loan.id == loanId } }

    override fun observeLoan(loanId: Long): Flow<Loan?> =
        loanDao.observeById(loanId).map { it?.toDomain() }

    override fun observeLoanEntries(loanId: Long): Flow<List<LedgerEntry>> =
        ledgerDao.observeByLoanId(loanId).map { list -> list.map { it.toDomain() } }

    override suspend fun getLoan(loanId: Long): Loan? = loanDao.getById(loanId)?.toDomain()

    private fun summaryFor(loan: Loan, entries: List<LedgerEntry>): LoanSummary {
        var disbursed = 0L
        var repaidPrincipal = 0L
        var repaidInterest = 0L
        entries.forEach { entry ->
            val magnitude = if (entry.amount.paise < 0) -entry.amount.paise else entry.amount.paise
            when (entry.kind) {
                EntryKind.LOAN_DISBURSEMENT -> disbursed += magnitude
                EntryKind.LOAN_REPAYMENT_PRINCIPAL -> repaidPrincipal += magnitude
                EntryKind.LOAN_REPAYMENT_INTEREST -> repaidInterest += magnitude
                else -> Unit
            }
        }
        return LoanSummary(
            loan = loan,
            disbursed = Money(disbursed),
            repaidPrincipal = Money(repaidPrincipal),
            repaidInterest = Money(repaidInterest),
            outstanding = Money((disbursed - repaidPrincipal).coerceAtLeast(0L)),
        )
    }

    private suspend fun checkAvailable(accountId: Long, deltaPaise: Long) {
        val balance = accountDao.balancePaise(accountId) ?: throw DomainException("Account not found")
        val earmarked = goalDao.totalEarmarkedForAccountPaise(accountId)
        if (balance + deltaPaise < earmarked) {
            throw DomainException("Insufficient unallocated balance in this account (goal funds are earmarked)")
        }
    }

    override suspend fun createLoan(
        personName: String,
        direction: LoanDirection,
        principal: Money,
        accountId: Long,
        startDateEpochDay: Long,
        dueDateEpochDay: Long?,
        interestRateBps: Int?,
        notes: String?,
    ): Long {
        val cleanName = personName.trim()
        if (cleanName.isEmpty()) throw DomainException("Person or lender name is required")
        if (!principal.isPositive) throw DomainException("Loan amount must be greater than zero")
        if (dueDateEpochDay != null && dueDateEpochDay < startDateEpochDay) {
            throw DomainException("Due date cannot be before the start date")
        }
        if (interestRateBps != null && interestRateBps < 0) throw DomainException("Interest rate cannot be negative")

        return database.withTransaction {
            val account = accountDao.getById(accountId) ?: throw DomainException("Account not found")
            if (account.archivedAt != null) throw DomainException("Archived accounts cannot be used for new loans")
            val signedAmount = if (direction == LoanDirection.LENT) -principal.paise else principal.paise
            checkAvailable(accountId, signedAmount)
            val createdAt = System.currentTimeMillis()
            val loanId = loanDao.insert(
                LoanEntity(
                    personName = cleanName,
                    direction = direction.name,
                    principalPaise = principal.paise,
                    interestRateBps = interestRateBps,
                    startDateEpochDay = startDateEpochDay,
                    dueDateEpochDay = dueDateEpochDay,
                    status = LoanStatus.ACTIVE.name,
                    notes = notes?.trim()?.takeIf { it.isNotEmpty() },
                    archivedAt = null,
                    createdAt = createdAt,
                ),
            )
            ledgerDao.insert(
                LedgerEntryEntity(
                    accountId = accountId,
                    kind = EntryKind.LOAN_DISBURSEMENT.name,
                    amountPaise = signedAmount,
                    dateEpochDay = startDateEpochDay,
                    createdAt = createdAt,
                    categoryId = null,
                    groupId = null,
                    loanId = loanId,
                    refundOfEntryId = null,
                    instrumentId = null,
                    importId = null,
                    description = if (direction == LoanDirection.LENT) "Loan lent to $cleanName" else "Loan borrowed from $cleanName",
                    note = notes?.trim()?.takeIf { it.isNotEmpty() },
                ),
            )
            loanId
        }
    }

    override suspend fun recordRepayment(
        loanId: Long,
        accountId: Long,
        principal: Money,
        interest: Money,
        dateEpochDay: Long,
        note: String?,
    ): Long {
        if (principal.isNegative || interest.isNegative) throw DomainException("Repayment amounts cannot be negative")
        if (!principal.isPositive && !interest.isPositive) throw DomainException("Enter a principal or interest amount")
        return database.withTransaction {
            val loanEntity = loanDao.getById(loanId) ?: throw DomainException("Loan not found")
            val loan = loanEntity.toDomain()
            if (loan.archivedAt != null) throw DomainException("Archived loans cannot receive repayments")
            val entries = ledgerDao.getByLoanId(loanId).map { it.toDomain() }
            val summary = summaryFor(loan, entries)
            if (loan.status == LoanStatus.CLOSED && summary.outstanding.isZero) {
                throw DomainException("This loan is already settled")
            }
            if (principal.paise > summary.outstanding.paise) {
                throw DomainException("Principal repayment exceeds the outstanding balance")
            }
            val account = accountDao.getById(accountId) ?: throw DomainException("Account not found")
            if (account.archivedAt != null) throw DomainException("Archived accounts cannot be used for repayments")

            val sign = if (loan.direction == LoanDirection.BORROWED) -1L else 1L
            val cashDelta = (principal.paise + interest.paise) * sign
            checkAvailable(accountId, cashDelta)

            val groupId = UUID.randomUUID().toString()
            val createdAt = System.currentTimeMillis()
            val description = if (loan.direction == LoanDirection.BORROWED) {
                "Repayment to ${loan.personName}"
            } else {
                "Repayment from ${loan.personName}"
            }
            var firstEntryId = 0L
            if (principal.isPositive) {
                firstEntryId = ledgerDao.insert(
                    LedgerEntryEntity(
                        accountId = accountId,
                        kind = EntryKind.LOAN_REPAYMENT_PRINCIPAL.name,
                        amountPaise = principal.paise * sign,
                        dateEpochDay = dateEpochDay,
                        createdAt = createdAt,
                        categoryId = null,
                        groupId = groupId,
                        loanId = loanId,
                        refundOfEntryId = null,
                        instrumentId = null,
                        importId = null,
                        description = description,
                        note = note?.trim()?.takeIf { it.isNotEmpty() },
                    ),
                )
            }
            if (interest.isPositive) {
                val id = ledgerDao.insert(
                    LedgerEntryEntity(
                        accountId = accountId,
                        kind = EntryKind.LOAN_REPAYMENT_INTEREST.name,
                        amountPaise = interest.paise * sign,
                        dateEpochDay = dateEpochDay,
                        createdAt = createdAt,
                        categoryId = null,
                        groupId = groupId,
                        loanId = loanId,
                        refundOfEntryId = null,
                        instrumentId = null,
                        importId = null,
                        description = description,
                        note = note?.trim()?.takeIf { it.isNotEmpty() },
                    ),
                )
                if (firstEntryId == 0L) firstEntryId = id
            }
            val newOutstanding = summary.outstanding.paise - principal.paise
            if (newOutstanding == 0L) {
                loanDao.update(loanEntity.copy(status = LoanStatus.CLOSED.name))
            }
            firstEntryId
        }
    }

    override suspend fun updateLoan(loan: Loan) {
        val existing = loanDao.getById(loan.id) ?: throw DomainException("Loan not found")
        val cleanName = loan.personName.trim()
        if (cleanName.isEmpty()) throw DomainException("Person or lender name is required")
        if (loan.dueDateEpochDay != null && loan.dueDateEpochDay < existing.startDateEpochDay) {
            throw DomainException("Due date cannot be before the start date")
        }
        if (loan.interestRateBps != null && loan.interestRateBps < 0) {
            throw DomainException("Interest rate cannot be negative")
        }
        loanDao.update(
            existing.copy(
                personName = cleanName,
                dueDateEpochDay = loan.dueDateEpochDay,
                interestRateBps = loan.interestRateBps,
                notes = loan.notes?.trim()?.takeIf { it.isNotEmpty() },
            ),
        )
    }

    override suspend fun archiveLoan(loanId: Long) {
        val existing = loanDao.getById(loanId) ?: throw DomainException("Loan not found")
        loanDao.update(existing.copy(archivedAt = System.currentTimeMillis()))
    }

    override suspend fun deleteLoan(loanId: Long) {
        database.withTransaction {
            loanDao.getById(loanId) ?: throw DomainException("Loan not found")
            if (ledgerDao.getByLoanId(loanId).isNotEmpty()) {
                throw DomainException("Archive this loan instead; its disbursement and repayment history must be preserved")
            }
            loanDao.deleteById(loanId)
        }
    }
}
