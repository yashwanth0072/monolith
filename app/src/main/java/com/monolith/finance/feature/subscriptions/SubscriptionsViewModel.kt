package com.monolith.finance.feature.subscriptions

import androidx.lifecycle.viewModelScope
import com.monolith.finance.core.common.MonolithViewModel
import com.monolith.finance.core.datetime.IntervalUnit
import com.monolith.finance.core.money.Money
import com.monolith.finance.core.money.MoneyFormatter
import com.monolith.finance.domain.model.Account
import com.monolith.finance.domain.model.BillingCycle
import com.monolith.finance.domain.model.Category
import com.monolith.finance.domain.model.CategoryKind
import com.monolith.finance.domain.model.DomainException
import com.monolith.finance.domain.model.PaymentInstrument
import com.monolith.finance.domain.model.Subscription
import com.monolith.finance.domain.model.SubscriptionStatus
import com.monolith.finance.domain.model.SubscriptionSummary
import com.monolith.finance.domain.repository.AccountRepository
import com.monolith.finance.domain.repository.CategoryRepository
import com.monolith.finance.domain.repository.InstrumentRepository
import com.monolith.finance.domain.repository.SubscriptionRepository
import com.monolith.finance.domain.usecase.SubscriptionScheduleCalculator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SubscriptionsUiState(
    val loading: Boolean = true,
    val active: List<SubscriptionSummary> = emptyList(),
    val inactive: List<SubscriptionSummary> = emptyList(),
    val categories: List<Category> = emptyList(),
    val accounts: List<Account> = emptyList(),
    val instruments: List<PaymentInstrument> = emptyList(),
    val monthlyEquivalent: Money = Money.ZERO,
    val annualEquivalent: Money = Money.ZERO,
    val upcomingCommitment: Money = Money.ZERO,
)

@HiltViewModel
class SubscriptionsViewModel @Inject constructor(
    private val subscriptionRepository: SubscriptionRepository,
    categoryRepository: CategoryRepository,
    accountRepository: AccountRepository,
    instrumentRepository: InstrumentRepository,
) : MonolithViewModel() {
    init {
        viewModelScope.launch {
            try {
                subscriptionRepository.ensureOccurrences()
            } catch (_: Exception) {
                // Worker retries in background.
            }
        }
    }

    val uiState = combine(
        subscriptionRepository.observeSummaries(),
        categoryRepository.observeActive(),
        accountRepository.observeActive(),
        instrumentRepository.observeActive(),
    ) { summaries, categories, accounts, instruments ->
        val active = summaries.filter { it.subscription.archivedAt == null && it.subscription.status == SubscriptionStatus.ACTIVE }
        val inactive = summaries.filter { it.subscription.archivedAt != null || it.subscription.status != SubscriptionStatus.ACTIVE }
        SubscriptionsUiState(
            loading = false,
            active = active,
            inactive = inactive,
            categories = categories.filter { it.kind == CategoryKind.EXPENSE },
            accounts = accounts,
            instruments = instruments,
            monthlyEquivalent = Money(active.sumOf { it.monthlyEquivalent.paise }),
            annualEquivalent = Money(active.sumOf { it.annualEquivalent.paise }),
            upcomingCommitment = Money(active.filter { it.nextDueEpochDay != null }.sumOf { it.subscription.amount.paise }),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SubscriptionsUiState())

    fun createSubscription(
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
            val amount = MoneyFormatter.parseInput(amountText) ?: throw DomainException("Enter a valid billing amount")
            if (!amount.isPositive) throw DomainException("Billing amount must be greater than zero")
            val category = categoryId ?: throw DomainException("Choose an expense category")
            val customCount = if (cycle == BillingCycle.CUSTOM) {
                customCountText?.trim()?.toIntOrNull() ?: throw DomainException("Enter a valid custom interval count")
            } else {
                null
            }
            val interval = SubscriptionScheduleCalculator.canonicalInterval(cycle, customUnit, customCount)
            subscriptionRepository.createSubscription(
                Subscription(
                    id = 0L,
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
                    status = SubscriptionStatus.ACTIVE,
                    reminderDaysBefore = 3,
                    autoRenew = autoRenew,
                    trialEndDateEpochDay = null,
                    notes = notes,
                    createdAt = 0L,
                    archivedAt = null,
                ),
            )
        }
    }
}
