package com.monolith.finance.domain.model

import com.monolith.finance.core.money.Money

data class Goal(
    val id: Long = 0L,
    val type: GoalType,
    val name: String,
    val target: Money,
    val startDateEpochDay: Long,
    val endDateEpochDay: Long?,
    val categoryId: Long?,
    val linkedAccountId: Long?,
    val status: GoalStatus,
    val description: String?,
    val createdAt: Long,
    val archivedAt: Long?,
)

data class GoalTrackingEntry(
    val id: Long = 0L,
    val goalId: Long,
    val delta: Money,
    val dateEpochDay: Long,
    val note: String?,
    val createdAt: Long,
)

data class GoalFundingEntry(
    val id: Long = 0L,
    val goalId: Long,
    val accountId: Long,
    val transferGroupId: String,
    val ledgerEntryId: Long,
    val delta: Money,
    val dateEpochDay: Long,
    val note: String?,
    val createdAt: Long,
)

data class GoalSummary(
    val goal: Goal,
    val progress: Money,
    val trackingTotal: Money,
    val fundedTotal: Money,
    val categoryName: String? = null,
    val linkedAccountName: String? = null,
) {
    val isLinkedSavings: Boolean get() = goal.type == GoalType.SAVINGS && goal.linkedAccountId != null
    val isTrackedSavings: Boolean get() = goal.type == GoalType.SAVINGS && goal.linkedAccountId == null
    val percent: Int
        get() = com.monolith.finance.core.money.PercentMath.percentCapped(progress.paise, goal.target.paise, 999)
    val remaining: Money get() = (goal.target - progress).coerceAtLeastZero()
}

private fun Money.coerceAtLeastZero(): Money = if (isNegative) Money.ZERO else this

data class SpendingGoalProgress(
    val goal: Goal,
    val spent: Money,
    val target: Money,
    val categoryName: String?,
) {
    val remaining: Money get() = if (spent.paise >= target.paise) Money.ZERO else Money(target.paise - spent.paise)
    val percent: Int
        get() = com.monolith.finance.core.money.PercentMath.percentCapped(spent.paise, target.paise, 999)
    val overTarget: Boolean get() = spent > target
}
