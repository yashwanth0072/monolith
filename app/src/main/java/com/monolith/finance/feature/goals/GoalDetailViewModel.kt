package com.monolith.finance.feature.goals

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.monolith.finance.core.common.MonolithViewModel
import com.monolith.finance.core.money.MoneyFormatter
import com.monolith.finance.domain.model.Account
import com.monolith.finance.domain.model.Category
import com.monolith.finance.domain.model.CategoryKind
import com.monolith.finance.domain.model.DomainException
import com.monolith.finance.domain.model.Goal
import com.monolith.finance.domain.model.GoalFundingEntry
import com.monolith.finance.domain.model.GoalSummary
import com.monolith.finance.domain.model.GoalTrackingEntry
import com.monolith.finance.domain.model.GoalType
import com.monolith.finance.domain.repository.AccountRepository
import com.monolith.finance.domain.repository.CategoryRepository
import com.monolith.finance.domain.repository.GoalRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class GoalDetailUiState(
    val loading: Boolean = true,
    val summary: GoalSummary? = null,
    val tracking: List<GoalTrackingEntry> = emptyList(),
    val funding: List<GoalFundingEntry> = emptyList(),
    val accounts: List<Account> = emptyList(),
    val categories: List<Category> = emptyList(),
)

@HiltViewModel
class GoalDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val goalRepository: GoalRepository,
    accountRepository: AccountRepository,
    categoryRepository: CategoryRepository,
) : MonolithViewModel() {
    private val goalId: Long = savedStateHandle.get<Long>("goalId") ?: 0L

    val uiState: StateFlow<GoalDetailUiState> = combine(
        goalRepository.observeSummary(goalId),
        goalRepository.observeTracking(goalId),
        goalRepository.observeFunding(goalId),
        accountRepository.observeActive(),
        categoryRepository.observeActive(),
    ) { summary, tracking, funding, accounts, categories ->
        GoalDetailUiState(
            loading = false,
            summary = summary,
            tracking = tracking,
            funding = funding,
            accounts = accounts,
            categories = categories.filter { it.kind == CategoryKind.EXPENSE },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), GoalDetailUiState())

    private val _deleted = MutableStateFlow(false)
    val deleted: StateFlow<Boolean> = _deleted.asStateFlow()
    fun clearDeleted() { _deleted.value = false }

    private fun parsePositive(text: String, field: String) =
        (MoneyFormatter.parseInput(text) ?: throw DomainException("Enter a valid $field amount")).also {
            if (!it.isPositive) throw DomainException("$field must be greater than zero")
        }

    fun addContribution(amountText: String, sourceAccountId: Long?, dateEpochDay: Long, note: String?) {
        launchAction {
            val amount = parsePositive(amountText, "contribution")
            goalRepository.addContribution(goalId, amount, sourceAccountId, dateEpochDay, note)
        }
    }

    fun releaseFunds(amountText: String, destinationAccountId: Long?, dateEpochDay: Long, note: String?) {
        launchAction {
            val amount = parsePositive(amountText, "release")
            goalRepository.releaseFunds(goalId, amount, destinationAccountId, dateEpochDay, note)
        }
    }

    fun updateGoal(
        name: String,
        targetText: String,
        startDateEpochDay: Long,
        endDateEpochDay: Long?,
        categoryId: Long?,
        linkedAccountId: Long?,
        description: String?,
    ) {
        launchAction {
            val current = goalRepository.getGoal(goalId) ?: throw DomainException("Goal not found")
            val target = parsePositive(targetText, "target")
            if (endDateEpochDay != null && endDateEpochDay < startDateEpochDay) {
                throw DomainException("End date cannot be before start date")
            }
            val updated = current.copy(
                name = name,
                target = target,
                startDateEpochDay = startDateEpochDay,
                endDateEpochDay = endDateEpochDay,
                categoryId = if (current.type == GoalType.SPENDING) categoryId else null,
                linkedAccountId = if (current.type == GoalType.SAVINGS) linkedAccountId else null,
                description = description,
            )
            goalRepository.updateGoal(updated)
        }
    }

    fun archiveGoal() {
        launchAction { goalRepository.archiveGoal(goalId) }
    }

    fun unarchiveGoal() {
        launchAction { goalRepository.unarchiveGoal(goalId) }
    }

    fun deleteGoal() {
        launchAction {
            goalRepository.deleteGoal(goalId)
            _deleted.value = true
        }
    }
}
