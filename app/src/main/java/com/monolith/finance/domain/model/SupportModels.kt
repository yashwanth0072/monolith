package com.monolith.finance.domain.model

import com.monolith.finance.core.money.Money

data class Attachment(
    val id: Long = 0L,
    val localFilePath: String,
    val mimeType: String,
    val sha256: String,
    val sizeBytes: Long,
    val createdAt: Long,
    val originalFileName: String?,
    val linkedEntryId: Long?,
    val linkedImportId: Long?,
)

data class ImportRecord(
    val id: Long = 0L,
    val fileName: String,
    val sourceType: String?,
    val status: ImportStatus,
    val importedAt: Long,
    val accountId: Long?,
    val rowCount: Int,
    val importedCount: Int,
    val skippedCount: Int,
    val totalIncome: Money,
    val totalExpense: Money,
    val fileHash: String?,
    val notes: String?,
)

data class ImportPreviewRow(
    val lineNumber: Int,
    val dateEpochDay: Long,
    val description: String,
    val amount: Money,
    val kind: EntryKind,
    val categoryName: String?,
    val error: String? = null,
    val duplicate: Boolean = false,
    val fingerprint: String,
)

data class AppSettings(
    val hideBalances: Boolean = false,
    val defaultAccountId: Long? = null,
    val defaultTransactionType: String = TransactionTypeOption.EXPENSE.name,
)
