package com.monolith.finance.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "accounts",
    indices = [Index("archivedAt")],
)
data class AccountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val institution: String,
    val type: String,
    val openingBalancePaise: Long,
    val last4: String?,
    val creditLimitPaise: Long?,
    val dueDateEpochDay: Long?,
    val archivedAt: Long?,
    val createdAt: Long,
    val sortOrder: Int = 0,
)

@Entity(
    tableName = "categories",
    indices = [Index("kind"), Index("archivedAt")],
)
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val kind: String,
    val icon: String?,
    val color: String?,
    val archivedAt: Long?,
    val sortOrder: Int = 0,
)

@Entity(
    tableName = "payment_instruments",
    foreignKeys = [
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["linkedAccountId"],
            onDelete = ForeignKey.NO_ACTION,
        ),
    ],
    indices = [Index("linkedAccountId"), Index("archivedAt")],
)
data class PaymentInstrumentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val type: String,
    val linkedAccountId: Long,
    val last4: String?,
    val network: String?,
    val notes: String?,
    val archivedAt: Long?,
    val createdAt: Long,
)
