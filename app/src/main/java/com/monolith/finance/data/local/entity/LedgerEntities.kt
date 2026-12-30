package com.monolith.finance.data.local.entity

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "import_records",
    foreignKeys = [
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["accountId"],
            onDelete = ForeignKey.NO_ACTION,
        ),
    ],
    indices = [Index("accountId")],
)
data class ImportRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val fileName: String,
    val sourceType: String?,
    val status: String,
    val importedAt: Long,
    val accountId: Long?,
    val rowCount: Int,
    val importedCount: Int,
    val skippedCount: Int,
    val totalIncomePaise: Long,
    val totalExpensePaise: Long,
    val fileHash: String?,
    val notes: String?,
)

@Entity(
    tableName = "transfer_groups",
    foreignKeys = [
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["fromAccountId"],
            onDelete = ForeignKey.NO_ACTION,
        ),
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["toAccountId"],
            onDelete = ForeignKey.NO_ACTION,
        ),
    ],
    indices = [Index("fromAccountId"), Index("toAccountId")],
)
data class TransferGroupEntity(
    @PrimaryKey val id: String,
    val fromAccountId: Long,
    val toAccountId: Long,
    val dateEpochDay: Long,
    val note: String?,
    val createdAt: Long,
)

@Entity(
    tableName = "ledger_entries",
    foreignKeys = [
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["accountId"],
            onDelete = ForeignKey.NO_ACTION,
        ),
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.NO_ACTION,
        ),
        ForeignKey(
            entity = LoanEntity::class,
            parentColumns = ["id"],
            childColumns = ["loanId"],
            onDelete = ForeignKey.NO_ACTION,
        ),
        ForeignKey(
            entity = LedgerEntryEntity::class,
            parentColumns = ["id"],
            childColumns = ["refundOfEntryId"],
            onDelete = ForeignKey.NO_ACTION,
        ),
        ForeignKey(
            entity = PaymentInstrumentEntity::class,
            parentColumns = ["id"],
            childColumns = ["instrumentId"],
            onDelete = ForeignKey.NO_ACTION,
        ),
        ForeignKey(
            entity = ImportRecordEntity::class,
            parentColumns = ["id"],
            childColumns = ["importId"],
            onDelete = ForeignKey.NO_ACTION,
        ),
    ],
    indices = [
        Index("accountId"),
        Index("categoryId"),
        Index("groupId"),
        Index("loanId"),
        Index("refundOfEntryId"),
        Index("instrumentId"),
        Index("importId"),
        Index(value = ["groupId", "kind"], unique = true),
        Index("dateEpochDay"),
    ],
)
data class LedgerEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val accountId: Long,
    val kind: String,
    val amountPaise: Long,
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

data class LedgerEntryDetailRow(
    @Embedded val entry: LedgerEntryEntity,
    val accountName: String,
    val accountInstitution: String,
    val accountLast4: String?,
    val accountType: String,
    val categoryName: String?,
    val instrumentName: String?,
)
