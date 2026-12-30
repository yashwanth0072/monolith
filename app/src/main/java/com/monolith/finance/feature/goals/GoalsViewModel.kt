package com.monolith.finance.feature.goals

import androidx.lifecycle.viewModelScope
import com.monolith.finance.core.common.MonolithViewModel
import com.monolith.finance.core.money.Money
import com.monolith.finance.core.money.MoneyFormatter
import com.monolith.finance.core.money.PercentMath
import com.monolith.finance.domain.model.Account
import com.monolith.finance.domain.model.Category
import com.monolith.finance.domain.model.CategoryKind
import com.monolith.finance.domain.model.DomainException
import com.monolith.finance.domain.model.GoalSummary
import com.monolith.finance.domain.model.GoalType
import com.monolith.finance.domain.repository.AccountRepository
import com.monolith.finance.domain.repository.CategoryRepository
import com.monolith.finance.domain.repository.GoalRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class GoalsUiState(
    val loading: Boolean = true,
    val activeGoals: List<GoalSummary> = emptyList(),
    val archivedGoals: List<GoalSummary> = emptyList(),
    val accounts: List<Account> = emptyList(),
    val categories: List<Category> = emptyList(),
    val totalProgress: Money = Money.ZERO,
    val totalTarget: Money = Money.ZERO,
    val overallPercent: Int = 0,
)

@HiltViewModel
class GoalsViewModel @Inject constructor(
    private val goalRepository: GoalRepository,
    accountRepository: AccountRepository,
    categoryRepository: CategoryRepository,
) : MonolithViewModel() {
    val uiState = combine(
        goalRepository.observeSummaries(),
        accountRepository.observeActive(),
        categoryRepository.observeActive(),
    ) { summaries, accounts, categories ->
        val active = summaries.filter { it.goal.archivedAt == null }
        val archived = summaries.filter { it.goal.archivedAt != null }
        val totalProgress = Money(active.sumOf { it.progress.paise })
        val totalTarget = Money(active.sumOf { it.goal.target.paise })
        GoalsUiState(
            loading = false,
            activeGoals = active,
            archivedGoals = archived,
            accounts = accounts,
            categories = categories.filter { it.kind == CategoryKind.EXPENSE },
            totalProgress = totalProgress,
            totalTarget = totalTarget,
            overallPercent = PercentMath.percentCapped(totalProgress.paise, totalTarget.paise, 999),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), GoalsUiState())

    fun createGoal(
        type: GoalType,
        name: String,
        targetText: String,
        startDateEpochDay: Long,
        endDateEpochDay: Long?,
        categoryId: Long?,
        linkedAccountId: Long?,
        description: String?,
    ) {
        launchAction {
            val target = MoneyFormatter.parseInput(targetText) ?: throw DomainException("Enter a valid target amount")
            if (!target.isPositive) throw DomainException("Target amount must be greater than zero")
            if (endDateEpochDay != null && endDateEpochDay < startDateEpochDay) {
                throw DomainException("End date cannot be before start date")
            }
            goalRepository.createGoal(
                type = type,
                name = name,
                target = target,
                startDateEpochDay = startDateEpochDay,
                endDateEpochDay = endDateEpochDay,
                categoryId = if (type == GoalType.SPENDING) categoryId else null,
                linkedAccountId = if (type == GoalType.SAVINGS) linkedAccountId else null,
                description = description,
            )
        }
    }
}
