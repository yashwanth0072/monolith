package com.monolith.finance.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "subscriptions",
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
            childColumns = ["accountId"],
            onDelete = ForeignKey.NO_ACTION,
        ),
        ForeignKey(
            entity = PaymentInstrumentEntity::class,
            parentColumns = ["id"],
            childColumns = ["instrumentId"],
            onDelete = ForeignKey.NO_ACTION,
        ),
    ],
    indices = [Index("categoryId"), Index("accountId"), Index("instrumentId"), Index("archivedAt")],
)
data class SubscriptionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val provider: String?,
    val amountPaise: Long,
    val billingCycle: String,
    val intervalUnit: String,
    val intervalCount: Int,
    val startDateEpochDay: Long,
    val categoryId: Long,
    val accountId: Long?,
    val instrumentId: Long?,
    val status: String,
    val reminderDaysBefore: Int,
    val autoRenew: Boolean,
    val trialEndDateEpochDay: Long?,
    val notes: String?,
    val createdAt: Long,
    val archivedAt: Long?,
)

@Entity(
    tableName = "subscription_occurrences",
    foreignKeys = [
        ForeignKey(
            entity = SubscriptionEntity::class,
            parentColumns = ["id"],
            childColumns = ["subscriptionId"],
            onDelete = ForeignKey.NO_ACTION,
        ),
        ForeignKey(
            entity = LedgerEntryEntity::class,
            parentColumns = ["id"],
            childColumns = ["confirmedEntryId"],
            onDelete = ForeignKey.NO_ACTION,
        ),
    ],
    indices = [
        Index("subscriptionId"),
        Index(value = ["subscriptionId", "dueDateEpochDay"], unique = true),
        Index(value = ["confirmedEntryId"], unique = true),
        Index("dueDateEpochDay"),
    ],
)
data class SubscriptionOccurrenceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val subscriptionId: Long,
    val dueDateEpochDay: Long,
    val amountPaise: Long,
    val status: String,
    val confirmedEntryId: Long?,
    val confirmedAt: Long?,
    val createdAt: Long,
)
