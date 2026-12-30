package com.monolith.finance.feature.loans

import androidx.lifecycle.viewModelScope
import com.monolith.finance.core.common.MonolithViewModel
import com.monolith.finance.core.money.Money
import com.monolith.finance.core.money.MoneyFormatter
import com.monolith.finance.domain.model.Account
import com.monolith.finance.domain.model.DomainException
import com.monolith.finance.domain.model.LoanDirection
import com.monolith.finance.domain.model.LoanStatus
import com.monolith.finance.domain.model.LoanSummary
import com.monolith.finance.domain.repository.AccountRepository
import com.monolith.finance.domain.repository.LoanRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class LoansUiState(
    val loading: Boolean = true,
    val summaries: List<LoanSummary> = emptyList(),
    val accounts: List<Account> = emptyList(),
    val totalReceivable: Money = Money.ZERO,
    val totalPayable: Money = Money.ZERO,
    val netOutstanding: Money = Money.ZERO,
    val activeCount: Int = 0,
    val settledCount: Int = 0,
)

@HiltViewModel
class LoansViewModel @Inject constructor(
    private val loanRepository: LoanRepository,
    accountRepository: AccountRepository,
) : MonolithViewModel() {
    val uiState = combine(
        loanRepository.observeSummaries(),
        accountRepository.observeActive(),
    ) { summaries, accounts ->
        val openLoans = summaries.filter { it.loan.archivedAt == null && it.loan.status != LoanStatus.CLOSED }
        val settled = summaries.filter { it.loan.status == LoanStatus.CLOSED || it.loan.archivedAt != null }
        val receivable = Money(openLoans.filter { it.loan.direction == LoanDirection.LENT }.sumOf { it.outstanding.paise })
        val payable = Money(openLoans.filter { it.loan.direction == LoanDirection.BORROWED }.sumOf { it.outstanding.paise })
        LoansUiState(
            loading = false,
            summaries = summaries,
            accounts = accounts,
            totalReceivable = receivable,
            totalPayable = payable,
            netOutstanding = receivable - payable,
            activeCount = openLoans.size,
            settledCount = settled.size,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), LoansUiState())

    fun createLoan(
        personName: String,
        direction: LoanDirection,
        principalText: String,
        accountId: Long?,
        startDateEpochDay: Long,
        dueDateEpochDay: Long?,
        interestRateText: String?,
        notes: String?,
    ) {
        launchAction {
            val principal = MoneyFormatter.parseInput(principalText) ?: throw DomainException("Enter a valid loan amount")
            if (!principal.isPositive) throw DomainException("Loan amount must be greater than zero")
            val account = accountId ?: throw DomainException("Choose an account")
            val bps = parseRateBps(interestRateText)
            if (dueDateEpochDay != null && dueDateEpochDay < startDateEpochDay) {
                throw DomainException("Due date cannot be before the start date")
            }
            loanRepository.createLoan(
                personName = personName,
                direction = direction,
                principal = principal,
                accountId = account,
                startDateEpochDay = startDateEpochDay,
                dueDateEpochDay = dueDateEpochDay,
                interestRateBps = bps,
                notes = notes,
            )
        }
    }

    private fun parseRateBps(text: String?): Int? {
        if (text.isNullOrBlank()) return null
        val parsed = MoneyFormatter.parseInput(text.trim().removeSuffix("%")) ?: throw DomainException("Enter a valid interest rate")
        if (parsed.isNegative || parsed.paise > 10_000L) throw DomainException("Interest rate must be between 0 and 100%")
        return parsed.paise.toInt()
    }
}
