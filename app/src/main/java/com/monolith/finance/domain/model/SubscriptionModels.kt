package com.monolith.finance.domain.model

import com.monolith.finance.core.datetime.IntervalUnit
import com.monolith.finance.core.money.Money

data class Subscription(
    val id: Long = 0L,
    val name: String,
    val provider: String?,
    val amount: Money,
    val billingCycle: BillingCycle,
    val intervalUnit: IntervalUnit,
    val intervalCount: Int,
    val startDateEpochDay: Long,
    val categoryId: Long,
    val accountId: Long?,
    val instrumentId: Long?,
    val status: SubscriptionStatus,
    val reminderDaysBefore: Int,
    val autoRenew: Boolean,
    val trialEndDateEpochDay: Long?,
    val notes: String?,
    val createdAt: Long,
    val archivedAt: Long?,
)

data class SubscriptionOccurrence(
    val id: Long = 0L,
    val subscriptionId: Long,
    val dueDateEpochDay: Long,
    val amount: Money,
    val status: OccurrenceStatus,
    val confirmedEntryId: Long?,
    val confirmedAt: Long?,
    val createdAt: Long,
)

data class SubscriptionSummary(
    val subscription: Subscription,
    val categoryName: String?,
    val accountName: String?,
    val instrumentName: String?,
    val monthlyEquivalent: Money,
    val annualEquivalent: Money,
    val nextDueEpochDay: Long?,
    val pendingOccurrences: Int,
    val confirmedCount: Int,
    val totalPaid: Money,
)
