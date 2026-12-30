package com.monolith.finance.data.repository

import androidx.room.withTransaction
import com.monolith.finance.core.money.Money
import com.monolith.finance.data.local.MonolithDatabase
import com.monolith.finance.data.local.dao.AccountDao
import com.monolith.finance.data.local.dao.AttachmentDao
import com.monolith.finance.data.local.dao.CategoryDao
import com.monolith.finance.data.local.dao.GoalDao
import com.monolith.finance.data.local.dao.ImportDao
import com.monolith.finance.data.local.dao.LedgerDao
import com.monolith.finance.data.local.entity.ImportRecordEntity
import com.monolith.finance.data.local.entity.LedgerEntryEntity
import com.monolith.finance.data.mapper.toDomain
import com.monolith.finance.domain.model.DomainException
import com.monolith.finance.domain.model.EntryKind
import com.monolith.finance.domain.model.ImportPreviewRow
import com.monolith.finance.domain.model.ImportRecord
import com.monolith.finance.domain.model.ImportStatus
import com.monolith.finance.domain.repository.ImportRepository
import com.monolith.finance.domain.usecase.CsvImportParser
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ImportRepositoryImpl @Inject constructor(
    private val database: MonolithDatabase,
    private val importDao: ImportDao,
    private val ledgerDao: LedgerDao,
    private val accountDao: AccountDao,
    private val categoryDao: CategoryDao,
    private val goalDao: GoalDao,
    private val attachmentDao: AttachmentDao,
) : ImportRepository {
    override fun observeImports(): Flow<List<ImportRecord>> =
        importDao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun getImport(importId: Long): ImportRecord? = importDao.getById(importId)?.toDomain()

    override suspend fun parseCsv(content: String, accountId: Long): List<ImportPreviewRow> {
        val parsed = CsvImportParser.parse(content)
        val existingEntries = ledgerDao.getAll()
            .filter { it.accountId == accountId && (it.kind == EntryKind.INCOME.name || it.kind == EntryKind.EXPENSE.name) }
        val existingFingerprints = existingEntries.mapNotNull { entry ->
            val kind = EntryKind.entries.firstOrNull { it.name == entry.kind } ?: return@mapNotNull null
            val magnitude = if (entry.amountPaise < 0L) -entry.amountPaise else entry.amountPaise
            CsvImportParser.fingerprint(
                accountId = accountId,
                dateEpochDay = entry.dateEpochDay,
                kind = kind,
                amount = Money(magnitude),
                description = entry.description.orEmpty(),
            )
        }.toHashSet()
        val seen = HashSet<String>()
        return parsed.map { row ->
            if (row.error == null && row.dateEpochDay != null) {
                val fingerprint = CsvImportParser.fingerprint(
                    accountId = accountId,
                    dateEpochDay = row.dateEpochDay,
                    kind = row.kind,
                    amount = row.amount,
                    description = row.description,
                )
                val duplicate = fingerprint in existingFingerprints || !seen.add(fingerprint)
                ImportPreviewRow(
                    lineNumber = row.lineNumber,
                    dateEpochDay = row.dateEpochDay,
                    description = row.description,
                    amount = row.amount,
                    kind = row.kind,
                    categoryName = row.categoryName,
                    error = null,
                    duplicate = duplicate,
                    fingerprint = fingerprint,
                )
            } else {
                ImportPreviewRow(
                    lineNumber = row.lineNumber,
                    dateEpochDay = row.dateEpochDay ?: 0L,
                    description = row.description,
                    amount = row.amount,
                    kind = row.kind,
                    categoryName = row.categoryName,
                    error = row.error ?: "Invalid row",
                    duplicate = false,
                    fingerprint = "",
                )
            }
        }
    }

    override suspend fun importRows(
        rows: List<ImportPreviewRow>,
        fileName: String,
        sourceType: String?,
        accountId: Long,
        fileHash: String?,
    ): Long {
        val validRows = rows.filter { it.error == null && !it.duplicate && it.dateEpochDay != 0L && it.amount.isPositive }
        if (validRows.isEmpty()) throw DomainException("There are no valid rows to import")
        return database.withTransaction {
            val account = accountDao.getById(accountId) ?: throw DomainException("Destination account not found")
            if (account.archivedAt != null) throw DomainException("Archived accounts cannot receive imports")
            val now = System.currentTimeMillis()
            val totalIncome = validRows.filter { it.kind == EntryKind.INCOME }.sumOf { it.amount.paise }
            val totalExpense = validRows.filter { it.kind == EntryKind.EXPENSE }.sumOf { it.amount.paise }
            val importId = importDao.insert(
                ImportRecordEntity(
                    fileName = fileName,
                    sourceType = sourceType?.trim()?.takeIf { it.isNotEmpty() },
                    status = ImportStatus.COMPLETED.name,
                    importedAt = now,
                    accountId = accountId,
                    rowCount = rows.size,
                    importedCount = validRows.size,
                    skippedCount = rows.size - validRows.size,
                    totalIncomePaise = totalIncome,
                    totalExpensePaise = totalExpense,
                    fileHash = fileHash,
                    notes = null,
                ),
            )
            validRows.forEach { row ->
                val category = resolveCategory(row.kind, row.categoryName)
                val signedAmount = if (row.kind == EntryKind.EXPENSE) -row.amount.paise else row.amount.paise
                if (row.kind == EntryKind.EXPENSE) {
                    val balance = accountDao.balancePaise(accountId) ?: throw DomainException("Destination account not found")
                    val earmarked = goalDao.totalEarmarkedForAccountPaise(accountId)
                    if (balance + signedAmount < earmarked) {
                        throw DomainException("Import would overdraw the account or spend earmarked goal funds")
                    }
                }
                ledgerDao.insert(
                    LedgerEntryEntity(
                        accountId = accountId,
                        kind = row.kind.name,
                        amountPaise = signedAmount,
                        dateEpochDay = row.dateEpochDay,
                        createdAt = now,
                        categoryId = category,
                        groupId = null,
                        loanId = null,
                        refundOfEntryId = null,
                        instrumentId = null,
                        importId = importId,
                        description = row.description.trim().takeIf { it.isNotEmpty() } ?: "Imported transaction",
                        note = "Imported from $fileName",
                    ),
                )
            }
            importId
        }
    }

    private suspend fun resolveCategory(kind: EntryKind, categoryName: String?): Long {
        val trimmed = categoryName?.trim()?.takeIf { it.isNotEmpty() }
        if (trimmed != null) {
            categoryDao.findByNameAndKind(trimmed, kind.name)?.let { return it.id }
        }
        val candidates = categoryDao.getByKind(kind.name)
        val preferredName = if (kind == EntryKind.INCOME) "Other income" else "Other"
        val preferred = candidates.firstOrNull { it.name.equals(preferredName, ignoreCase = true) }
            ?: candidates.firstOrNull()
            ?: throw DomainException("No category available for ${kind.label} imports")
        return preferred.id
    }

    override suspend fun reverseImport(importId: Long) {
        database.withTransaction {
            val record = importDao.getById(importId) ?: throw DomainException("Import record not found")
            if (record.status != ImportStatus.COMPLETED.name) {
                throw DomainException("Only completed imports can be reversed")
            }
            val entries = ledgerDao.getByImportId(importId)
            entries.forEach { entry ->
                if (ledgerDao.dependentCount(entry.id) > 0) {
                    throw DomainException("Cannot reverse: a refund references an imported transaction")
                }
                if (attachmentDao.countByEntry(entry.id) > 0) {
                    throw DomainException("Cannot reverse: attachments are linked to imported transactions")
                }
            }
            val byAccount = entries.groupBy { it.accountId }
            byAccount.forEach { (accountId, list) ->
                val balance = accountDao.balancePaise(accountId) ?: throw DomainException("Account not found")
                val earmarked = goalDao.totalEarmarkedForAccountPaise(accountId)
                val removedSum = list.sumOf { it.amountPaise }
                if (balance - removedSum < earmarked) {
                    throw DomainException("Cannot reverse import: account would fall below earmarked goal funds")
                }
            }
            ledgerDao.deleteByImportId(importId)
            importDao.update(
                record.copy(
                    status = ImportStatus.REVERSED.name,
                    notes = "Reversed; imported transactions were removed",
                ),
            )
        }
    }
}
