package com.monolith.finance.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "goals",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.NO_ACTION,
        ),
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["linkedAccountId"],
            onDelete = ForeignKey.NO_ACTION,
        ),
    ],
    indices = [Index("categoryId"), Index("linkedAccountId"), Index("archivedAt")],
)
data class GoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val type: String,
    val name: String,
    val targetPaise: Long,
    val startDateEpochDay: Long,
    val endDateEpochDay: Long?,
    val categoryId: Long?,
    val linkedAccountId: Long?,
    val status: String,
    val description: String?,
    val createdAt: Long,
    val archivedAt: Long?,
)

@Entity(
    tableName = "goal_tracking_entries",
    foreignKeys = [
        ForeignKey(
            entity = GoalEntity::class,
            parentColumns = ["id"],
            childColumns = ["goalId"],
            onDelete = ForeignKey.NO_ACTION,
        ),
    ],
    indices = [Index("goalId")],
)
data class GoalTrackingEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val goalId: Long,
    val deltaPaise: Long,
    val dateEpochDay: Long,
    val note: String?,
    val createdAt: Long,
)

@Entity(
    tableName = "goal_funding_entries",
    foreignKeys = [
        ForeignKey(
            entity = GoalEntity::class,
            parentColumns = ["id"],
            childColumns = ["goalId"],
            onDelete = ForeignKey.NO_ACTION,
        ),
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["accountId"],
            onDelete = ForeignKey.NO_ACTION,
        ),
        ForeignKey(
            entity = TransferGroupEntity::class,
            parentColumns = ["id"],
            childColumns = ["transferGroupId"],
            onDelete = ForeignKey.NO_ACTION,
        ),
        ForeignKey(
            entity = LedgerEntryEntity::class,
            parentColumns = ["id"],
            childColumns = ["ledgerEntryId"],
            onDelete = ForeignKey.NO_ACTION,
        ),
    ],
    indices = [
        Index("goalId"),
        Index("accountId"),
        Index("transferGroupId"),
        Index(value = ["ledgerEntryId"], unique = true),
    ],
)
data class GoalFundingEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val goalId: Long,
    val accountId: Long,
    val transferGroupId: String,
    val ledgerEntryId: Long,
    val deltaPaise: Long,
    val dateEpochDay: Long,
    val note: String?,
    val createdAt: Long,
)
