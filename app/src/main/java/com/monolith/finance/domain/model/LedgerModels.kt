package com.monolith.finance.domain.model

import com.monolith.finance.core.money.Money

data class LedgerEntry(
    val id: Long = 0L,
    val accountId: Long,
    val kind: EntryKind,
    val amount: Money,
    val dateEpochDay: Long,
    val createdAt: Long,
    val categoryId: Long?,
    val groupId: String?,
    val loanId: Long?,
    val refundOfEntryId: Long?,
    val instrumentId: Long?,
    val importId: Long?,
    val description: String?,
    val note: String?,
)

data class LedgerEntryDetail(
    val entry: LedgerEntry,
    val accountName: String,
    val accountInstitution: String,
    val accountLast4: String?,
    val accountType: AccountType,
    val categoryName: String?,
    val instrumentName: String?,
)

data class TransferGroup(
    val id: String,
    val fromAccountId: Long,
    val toAccountId: Long,
    val dateEpochDay: Long,
    val note: String?,
    val createdAt: Long,
)

data class TransferRecord(
    val groupId: String,
    val fromAccountId: Long,
    val toAccountId: Long,
    val amount: Money,
    val dateEpochDay: Long,
    val note: String?,
    val goalId: Long?,
)
