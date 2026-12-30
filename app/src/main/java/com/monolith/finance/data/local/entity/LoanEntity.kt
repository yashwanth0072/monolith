package com.monolith.finance.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "loans",
    indices = [Index("status"), Index("archivedAt")],
)
data class LoanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val personName: String,
    val direction: String,
    val principalPaise: Long,
    val interestRateBps: Int?,
    val startDateEpochDay: Long,
    val dueDateEpochDay: Long?,
    val status: String,
    val notes: String?,
    val archivedAt: Long?,
    val createdAt: Long,
)
