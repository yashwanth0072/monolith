package com.monolith.finance.feature.subscriptions

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.monolith.finance.core.common.MonolithViewModel
import com.monolith.finance.core.datetime.IntervalUnit
import com.monolith.finance.core.money.MoneyFormatter
import com.monolith.finance.domain.model.Account
import com.monolith.finance.domain.model.BillingCycle
import com.monolith.finance.domain.model.Category
import com.monolith.finance.domain.model.CategoryKind
import com.monolith.finance.domain.model.DomainException
import com.monolith.finance.domain.model.PaymentInstrument
import com.monolith.finance.domain.model.Subscription
import com.monolith.finance.domain.model.SubscriptionOccurrence
import com.monolith.finance.domain.model.SubscriptionStatus
import com.monolith.finance.domain.model.SubscriptionSummary
import com.monolith.finance.domain.repository.AccountRepository
import com.monolith.finance.domain.repository.CategoryRepository
import com.monolith.finance.domain.repository.InstrumentRepository
import com.monolith.finance.domain.repository.SubscriptionRepository
import com.monolith.finance.domain.usecase.SubscriptionScheduleCalculator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SubscriptionDetailUiState(
    val loading: Boolean = true,
    val summary: SubscriptionSummary? = null,
    val occurrences: List<SubscriptionOccurrence> = emptyList(),
    val categories: List<Category> = emptyList(),
    val accounts: List<Account> = emptyList(),
    val instruments: List<PaymentInstrument> = emptyList(),
)

@HiltViewModel
class SubscriptionDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val subscriptionRepository: SubscriptionRepository,
    categoryRepository: CategoryRepository,
    accountRepository: AccountRepository,
    instrumentRepository: InstrumentRepository,
) : MonolithViewModel() {
    private val subscriptionId: Long = savedStateHandle.get<Long>("subscriptionId") ?: 0L

    init {
        viewModelScope.launch {
            try {
                subscriptionRepository.ensureOccurrences()
            } catch (_: Exception) {
            }
        }
    }

    val uiState: StateFlow<SubscriptionDetailUiState> = combine(
        subscriptionRepository.observeSummary(subscriptionId),
        subscriptionRepository.observeOccurrences(subscriptionId),
        categoryRepository.observeActive(),
        accountRepository.observeActive(),
        instrumentRepository.observeActive(),
    ) { summary, occurrences, categories, accounts, instruments ->
        SubscriptionDetailUiState(
            loading = false,
            summary = summary,
            occurrences = occurrences.sortedBy { it.dueDateEpochDay },
            categories = categories.filter { it.kind == CategoryKind.EXPENSE },
            accounts = accounts,
            instruments = instruments,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SubscriptionDetailUiState())

    private val _deleted = MutableStateFlow(false)
    val deleted: StateFlow<Boolean> = _deleted.asStateFlow()
    fun clearDeleted() { _deleted.value = false }

    fun confirmOccurrence(
        occurrenceId: Long?,
        accountId: Long?,
        instrumentId: Long?,
        dateEpochDay: Long,
        note: String?,
    ) {
        launchAction {
            val occId = occurrenceId ?: throw DomainException("Choose the occurrence to confirm")
            val accId = accountId ?: throw DomainException("Choose the payment account")
            subscriptionRepository.confirmOccurrence(occId, accId, instrumentId, dateEpochDay, note)
        }
    }

    fun skipOccurrence(occurrenceId: Long) {
        launchAction { subscriptionRepository.skipOccurrence(occurrenceId) }
    }

    fun updateSubscription(
        name: String,
        provider: String?,
        amountText: String,
        categoryId: Long?,
        cycle: BillingCycle,
        customUnit: IntervalUnit?,
        customCountText: String?,
        startDateEpochDay: Long,
        accountId: Long?,
        instrumentId: Long?,
        autoRenew: Boolean,
        notes: String?,
    ) {
        launchAction {
            val current = subscriptionRepository.getSubscription(subscriptionId)
                ?: throw DomainException("Subscription not found")
            val amount = MoneyFormatter.parseInput(amountText) ?: throw DomainException("Enter a valid billing amount")
            if (!amount.isPositive) throw DomainException("Billing amount must be greater than zero")
            val category = categoryId ?: throw DomainException("Choose an expense category")
            val customCount = if (cycle == BillingCycle.CUSTOM) {
                customCountText?.trim()?.toIntOrNull() ?: throw DomainException("Enter a valid custom interval count")
            } else {
                null
            }
            val interval = SubscriptionScheduleCalculator.canonicalInterval(cycle, customUnit, customCount)
            subscriptionRepository.updateSubscription(
                current.copy(
                    name = name,
                    provider = provider,
                    amount = amount,
                    billingCycle = cycle,
                    intervalUnit = interval.unit,
                    intervalCount = interval.count,
                    startDateEpochDay = startDateEpochDay,
                    categoryId = category,
                    accountId = accountId,
                    instrumentId = instrumentId,
                    autoRenew = autoRenew,
                    notes = notes,
                ),
            )
        }
    }

    fun setStatus(status: SubscriptionStatus) {
        launchAction { subscriptionRepository.setStatus(subscriptionId, status) }
    }

    fun archive() {
        launchAction { subscriptionRepository.archiveSubscription(subscriptionId) }
    }

    fun delete() {
        launchAction {
            subscriptionRepository.deleteSubscription(subscriptionId)
            _deleted.value = true
        }
    }
}
