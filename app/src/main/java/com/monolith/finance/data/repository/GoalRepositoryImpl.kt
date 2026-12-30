package com.monolith.finance.data.repository

import androidx.room.withTransaction
import com.monolith.finance.core.money.Money
import com.monolith.finance.data.local.MonolithDatabase
import com.monolith.finance.data.local.dao.AccountDao
import com.monolith.finance.data.local.dao.CategoryDao
import com.monolith.finance.data.local.dao.GoalDao
import com.monolith.finance.data.local.dao.LedgerDao
import com.monolith.finance.data.local.entity.GoalEntity
import com.monolith.finance.data.local.entity.GoalFundingEntryEntity
import com.monolith.finance.data.local.entity.GoalTrackingEntryEntity
import com.monolith.finance.data.mapper.toDomain
import com.monolith.finance.data.mapper.toEntity
import com.monolith.finance.domain.model.AccountType
import com.monolith.finance.domain.model.DomainException
import com.monolith.finance.domain.model.Goal
import com.monolith.finance.domain.model.GoalFundingEntry
import com.monolith.finance.domain.model.GoalStatus
import com.monolith.finance.domain.model.GoalSummary
import com.monolith.finance.domain.model.GoalTrackingEntry
import com.monolith.finance.domain.model.GoalType
import com.monolith.finance.domain.repository.GoalRepository
import com.monolith.finance.domain.repository.TransactionRepository
import com.monolith.finance.domain.usecase.ReportingCalculator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private data class GoalRaw(
    val goals: List<GoalEntity>,
    val tracking: List<GoalTrackingEntryEntity>,
    val funding: List<GoalFundingEntryEntity>,
)

@Singleton
class GoalRepositoryImpl @Inject constructor(
    private val database: MonolithDatabase,
    private val goalDao: GoalDao,
    private val accountDao: AccountDao,
    private val categoryDao: CategoryDao,
    private val ledgerDao: LedgerDao,
    private val transactionRepository: TransactionRepository,
) : GoalRepository {
    override fun observeSummaries(): Flow<List<GoalSummary>> {
        val rawFlow = combine(
            goalDao.observeGoals(),
            goalDao.observeAllTracking(),
            goalDao.observeAllFunding(),
        ) { goals, tracking, funding -> GoalRaw(goals, tracking, funding) }
        return combine(
            rawFlow,
            accountDao.observeAll(),
            categoryDao.observeAll(),
            ledgerDao.observeAll(),
        ) { raw, accounts, categories, entries ->
            val domainEntries = entries.map { it.toDomain() }
            raw.goals.map { goalEntity ->
                val goal = goalEntity.toDomain()
                val trackingTotal = raw.tracking.filter { it.goalId == goal.id }.sumOf { it.deltaPaise }
                val fundedTotal = raw.funding.filter { it.goalId == goal.id }.sumOf { it.deltaPaise }
                val progress = when (goal.type) {
                    GoalType.SPENDING -> ReportingCalculator.netSpendingForGoal(goal, domainEntries)
                    GoalType.SAVINGS -> if (goal.linkedAccountId != null) Money(fundedTotal) else Money(trackingTotal)
                    GoalType.ALLOCATION -> Money(trackingTotal)
                }
                GoalSummary(
                    goal = goal,
                    progress = progress,
                    trackingTotal = Money(trackingTotal),
                    fundedTotal = Money(fundedTotal),
                    categoryName = categories.firstOrNull { it.id == goal.categoryId }?.name,
                    linkedAccountName = accounts.firstOrNull { it.id == goal.linkedAccountId }?.name,
                )
            }
        }
    }

    override fun observeSummary(goalId: Long): Flow<GoalSummary?> =
        observeSummaries().map { list -> list.firstOrNull { it.goal.id == goalId } }

    override fun observeGoal(goalId: Long): Flow<Goal?> =
        goalDao.observeGoalById(goalId).map { it?.toDomain() }

    override fun observeTracking(goalId: Long): Flow<List<GoalTrackingEntry>> =
        goalDao.observeTracking(goalId).map { list -> list.map { it.toDomain() } }

    override fun observeFunding(goalId: Long): Flow<List<GoalFundingEntry>> =
        goalDao.observeFunding(goalId).map { list -> list.map { it.toDomain() } }

    override suspend fun getGoal(goalId: Long): Goal? = goalDao.getGoalById(goalId)?.toDomain()

    private suspend fun validateGoalFields(
        type: GoalType,
        name: String,
        target: Money,
        startDateEpochDay: Long,
        endDateEpochDay: Long?,
        categoryId: Long?,
        linkedAccountId: Long?,
    ) {
        if (name.isBlank()) throw DomainException("Goal name is required")
        if (!target.isPositive) throw DomainException("Target amount must be greater than zero")
        if (endDateEpochDay != null && endDateEpochDay < startDateEpochDay) {
            throw DomainException("End date cannot be before start date")
        }
        when (type) {
            GoalType.SAVINGS -> {
                if (categoryId != null) throw DomainException("Savings goals cannot be linked to a category")
                if (linkedAccountId != null) {
                    val account = accountDao.getById(linkedAccountId) ?: throw DomainException("Linked account not found")
                    if (account.archivedAt != null) throw DomainException("Linked account is archived")
                    if (account.type == AccountType.CREDIT_CARD.name) {
                        throw DomainException("A credit card cannot be linked as a savings goal account")
                    }
                }
            }
            GoalType.SPENDING -> {
                if (linkedAccountId != null) throw DomainException("Spending goals cannot be linked to an account")
                if (categoryId != null) {
                    val category = categoryDao.getById(categoryId) ?: throw DomainException("Category not found")
                    if (category.kind != "EXPENSE") throw DomainException("Spending goals require an expense category")
                    if (category.archivedAt != null) throw DomainException("Category is archived")
                }
            }
            GoalType.ALLOCATION -> {
                if (categoryId != null || linkedAccountId != null) {
                    throw DomainException("Allocation goals cannot be linked to an account or category")
                }
            }
        }
    }

    override suspend fun createGoal(
        type: GoalType,
        name: String,
        target: Money,
        startDateEpochDay: Long,
        endDateEpochDay: Long?,
        categoryId: Long?,
        linkedAccountId: Long?,
        description: String?,
    ): Long {
        validateGoalFields(type, name.trim(), target, startDateEpochDay, endDateEpochDay, categoryId, linkedAccountId)
        return goalDao.insertGoal(
            GoalEntity(
                type = type.name,
                name = name.trim(),
                targetPaise = target.paise,
                startDateEpochDay = startDateEpochDay,
                endDateEpochDay = endDateEpochDay,
                categoryId = categoryId,
                linkedAccountId = linkedAccountId,
                status = GoalStatus.ACTIVE.name,
                description = description?.trim()?.takeIf { it.isNotEmpty() },
                createdAt = System.currentTimeMillis(),
                archivedAt = null,
            ),
        )
    }

    override suspend fun updateGoal(goal: Goal) {
        database.withTransaction {
            val existing = goalDao.getGoalById(goal.id) ?: throw DomainException("Goal not found")
            val existingType = GoalType.entries.firstOrNull { it.name == existing.type } ?: GoalType.SAVINGS
            if (goal.type != existingType) throw DomainException("Goal type cannot be changed after creation")
            validateGoalFields(
                goal.type,
                goal.name.trim(),
                goal.target,
                goal.startDateEpochDay,
                goal.endDateEpochDay,
                goal.categoryId,
                goal.linkedAccountId,
            )
            if (existing.linkedAccountId != goal.linkedAccountId && goalDao.fundingCount(goal.id) > 0) {
                throw DomainException("The linked account cannot change while this goal has funding history")
            }
            goalDao.updateGoal(
                existing.copy(
                    name = goal.name.trim(),
                    targetPaise = goal.target.paise,
                    startDateEpochDay = goal.startDateEpochDay,
                    endDateEpochDay = goal.endDateEpochDay,
                    categoryId = goal.categoryId,
                    linkedAccountId = goal.linkedAccountId,
                    description = goal.description?.trim()?.takeIf { it.isNotEmpty() },
                ),
            )
        }
    }

    override suspend fun addContribution(
        goalId: Long,
        amount: Money,
        sourceAccountId: Long?,
        dateEpochDay: Long,
        note: String?,
    ) {
        if (!amount.isPositive) throw DomainException("Contribution amount must be greater than zero")
        val goal = getGoal(goalId) ?: throw DomainException("Goal not found")
        if (goal.archivedAt != null) throw DomainException("Archived goals cannot receive contributions")
        when {
            goal.type == GoalType.SPENDING -> throw DomainException("Spending goals track actual spending and cannot record contributions")
            goal.type == GoalType.SAVINGS && goal.linkedAccountId != null -> {
                val source = sourceAccountId ?: throw DomainException("Choose a source account to fund this linked goal")
                transactionRepository.recordTransfer(
                    fromAccountId = source,
                    toAccountId = goal.linkedAccountId,
                    amount = amount,
                    dateEpochDay = dateEpochDay,
                    note = note?.trim()?.takeIf { it.isNotEmpty() } ?: "Funding ${goal.name}",
                    goalId = goal.id,
                )
            }
            else -> {
                goalDao.insertTracking(
                    GoalTrackingEntryEntity(
                        goalId = goal.id,
                        deltaPaise = amount.paise,
                        dateEpochDay = dateEpochDay,
                        note = note?.trim()?.takeIf { it.isNotEmpty() },
                        createdAt = System.currentTimeMillis(),
                    ),
                )
            }
        }
    }

    override suspend fun releaseFunds(
        goalId: Long,
        amount: Money,
        destinationAccountId: Long?,
        dateEpochDay: Long,
        note: String?,
    ) {
        if (!amount.isPositive) throw DomainException("Release amount must be greater than zero")
        val goal = getGoal(goalId) ?: throw DomainException("Goal not found")
        if (goal.archivedAt != null) throw DomainException("Archived goals cannot release funds")
        when {
            goal.type == GoalType.SPENDING -> throw DomainException("Spending goals do not hold funds")
            goal.type == GoalType.SAVINGS && goal.linkedAccountId != null -> {
                val destination = destinationAccountId ?: throw DomainException("Choose a destination account to release funds")
                transactionRepository.recordTransfer(
                    fromAccountId = goal.linkedAccountId,
                    toAccountId = destination,
                    amount = amount,
                    dateEpochDay = dateEpochDay,
                    note = note?.trim()?.takeIf { it.isNotEmpty() } ?: "Release funds from ${goal.name}",
                    goalId = goal.id,
                )
            }
            else -> {
                database.withTransaction {
                    val current = goalDao.trackingTotalPaise(goal.id)
                    if (amount.paise > current) throw DomainException("Cannot release more than the tracked progress")
                    goalDao.insertTracking(
                        GoalTrackingEntryEntity(
                            goalId = goal.id,
                            deltaPaise = -amount.paise,
                            dateEpochDay = dateEpochDay,
                            note = note?.trim()?.takeIf { it.isNotEmpty() },
                            createdAt = System.currentTimeMillis(),
                        ),
                    )
                }
            }
        }
    }

    override suspend fun archiveGoal(goalId: Long) {
        val existing = goalDao.getGoalById(goalId) ?: throw DomainException("Goal not found")
        goalDao.updateGoal(existing.copy(status = GoalStatus.ARCHIVED.name, archivedAt = System.currentTimeMillis()))
    }

    override suspend fun unarchiveGoal(goalId: Long) {
        val existing = goalDao.getGoalById(goalId) ?: throw DomainException("Goal not found")
        goalDao.updateGoal(existing.copy(status = GoalStatus.ACTIVE.name, archivedAt = null))
    }

    override suspend fun deleteGoal(goalId: Long) {
        database.withTransaction {
            goalDao.getGoalById(goalId) ?: throw DomainException("Goal not found")
            if (goalDao.trackingCount(goalId) > 0 || goalDao.fundingCount(goalId) > 0) {
                throw DomainException("Archive this goal instead; its contribution and funding history must be preserved")
            }
            goalDao.deleteGoalById(goalId)
        }
    }
}
