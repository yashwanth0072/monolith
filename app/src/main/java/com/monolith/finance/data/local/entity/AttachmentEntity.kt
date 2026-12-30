package com.monolith.finance.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "attachments",
    foreignKeys = [
        ForeignKey(
            entity = LedgerEntryEntity::class,
            parentColumns = ["id"],
            childColumns = ["linkedEntryId"],
            onDelete = ForeignKey.NO_ACTION,
        ),
        ForeignKey(
            entity = ImportRecordEntity::class,
            parentColumns = ["id"],
            childColumns = ["linkedImportId"],
            onDelete = ForeignKey.NO_ACTION,
        ),
    ],
    indices = [Index("linkedEntryId"), Index("linkedImportId"), Index("sha256")],
)
data class AttachmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val localFilePath: String,
    val mimeType: String,
    val sha256: String,
    val sizeBytes: Long,
    val createdAt: Long,
    val originalFileName: String?,
    val linkedEntryId: Long?,
    val linkedImportId: Long?,
)
