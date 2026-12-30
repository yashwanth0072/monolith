package com.monolith.finance.feature.instruments

import androidx.lifecycle.viewModelScope
import com.monolith.finance.core.common.MonolithViewModel
import com.monolith.finance.domain.model.Account
import com.monolith.finance.domain.model.DomainException
import com.monolith.finance.domain.model.InstrumentType
import com.monolith.finance.domain.model.PaymentInstrument
import com.monolith.finance.domain.repository.AccountRepository
import com.monolith.finance.domain.repository.InstrumentRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class InstrumentsUiState(
    val loading: Boolean = true,
    val instruments: List<PaymentInstrument> = emptyList(),
    val accounts: List<Account> = emptyList(),
    val accountNames: Map<Long, String> = emptyMap(),
)

@HiltViewModel
class InstrumentsViewModel @Inject constructor(
    private val instrumentRepository: InstrumentRepository,
    accountRepository: AccountRepository,
) : MonolithViewModel() {
    val uiState = combine(
        instrumentRepository.observeAll(),
        accountRepository.observeAll(),
    ) { instruments, accounts ->
        InstrumentsUiState(
            loading = false,
            instruments = instruments,
            accounts = accounts,
            accountNames = accounts.associate { it.id to it.name },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), InstrumentsUiState())

    fun create(accountId: Long?, label: String, type: InstrumentType, last4: String?, network: String?) {
        launchAction {
            val id = accountId ?: throw DomainException("Choose the linked account")
            instrumentRepository.create(label, type, id, last4, network, null)
        }
    }

    fun archive(id: Long) {
        launchAction { instrumentRepository.archive(id) }
    }

    fun delete(id: Long) {
        launchAction { instrumentRepository.delete(id) }
    }
}
