package com.monolith.finance.feature.loans

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.monolith.finance.core.common.MonolithViewModel
import com.monolith.finance.core.money.MoneyFormatter
import com.monolith.finance.domain.model.Account
import com.monolith.finance.domain.model.DomainException
import com.monolith.finance.domain.model.LedgerEntry
import com.monolith.finance.domain.model.LoanSummary
import com.monolith.finance.domain.repository.AccountRepository
import com.monolith.finance.domain.repository.LoanRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class LoanDetailUiState(
    val loading: Boolean = true,
    val summary: LoanSummary? = null,
    val entries: List<LedgerEntry> = emptyList(),
    val accounts: List<Account> = emptyList(),
)

@HiltViewModel
class LoanDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val loanRepository: LoanRepository,
    accountRepository: AccountRepository,
) : MonolithViewModel() {
    private val loanId: Long = savedStateHandle.get<Long>("loanId") ?: 0L

    val uiState: StateFlow<LoanDetailUiState> = combine(
        loanRepository.observeSummary(loanId),
        loanRepository.observeLoanEntries(loanId),
        accountRepository.observeAll(),
    ) { summary, entries, accounts ->
        LoanDetailUiState(
            loading = false,
            summary = summary,
            entries = entries.sortedByDescending { it.createdAt },
            accounts = accounts,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), LoanDetailUiState())

    private val _deleted = MutableStateFlow(false)
    val deleted: StateFlow<Boolean> = _deleted.asStateFlow()
    fun clearDeleted() { _deleted.value = false }

    private fun parseRateBps(text: String?): Int? {
        if (text.isNullOrBlank()) return null
        val parsed = MoneyFormatter.parseInput(text.trim().removeSuffix("%")) ?: throw DomainException("Enter a valid interest rate")
        if (parsed.isNegative || parsed.paise > 10_000L) throw DomainException("Interest rate must be between 0 and 100%")
        return parsed.paise.toInt()
    }

    fun recordRepayment(
        principalText: String,
        interestText: String,
        accountId: Long?,
        dateEpochDay: Long,
        note: String?,
    ) {
        launchAction {
            val principal = if (principalText.isBlank()) com.monolith.finance.core.money.Money.ZERO else {
                MoneyFormatter.parseInput(principalText) ?: throw DomainException("Enter a valid principal amount")
            }
            val interest = if (interestText.isBlank()) com.monolith.finance.core.money.Money.ZERO else {
                MoneyFormatter.parseInput(interestText) ?: throw DomainException("Enter a valid interest amount")
            }
            if (principal.isNegative || interest.isNegative) throw DomainException("Repayment amounts cannot be negative")
            if (!principal.isPositive && !interest.isPositive) throw DomainException("Enter a principal or interest amount")
            val account = accountId ?: throw DomainException("Choose an account")
            loanRepository.recordRepayment(loanId, account, principal, interest, dateEpochDay, note)
        }
    }

    fun updateLoan(personName: String, dueDateEpochDay: Long?, interestRateText: String?, notes: String?) {
        launchAction {
            val current = loanRepository.getLoan(loanId) ?: throw DomainException("Loan not found")
            if (personName.isBlank()) throw DomainException("Person or lender name is required")
            if (dueDateEpochDay != null && dueDateEpochDay < current.startDateEpochDay) {
                throw DomainException("Due date cannot be before the start date")
            }
            loanRepository.updateLoan(
                current.copy(
                    personName = personName,
                    dueDateEpochDay = dueDateEpochDay,
                    interestRateBps = parseRateBps(interestRateText),
                    notes = notes,
                ),
            )
        }
    }

    fun archiveLoan() {
        launchAction { loanRepository.archiveLoan(loanId) }
    }

    fun deleteLoan() {
        launchAction {
            loanRepository.deleteLoan(loanId)
            _deleted.value = true
        }
    }
}
