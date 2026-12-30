package com.monolith.finance.feature.settings

import android.content.Context
import androidx.lifecycle.viewModelScope
import com.monolith.finance.core.common.MonolithViewModel
import com.monolith.finance.domain.model.Account
import com.monolith.finance.domain.model.AppSettings
import com.monolith.finance.domain.repository.AccountRepository
import com.monolith.finance.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val loading: Boolean = true,
    val settings: AppSettings = AppSettings(),
    val accounts: List<Account> = emptyList(),
    val appVersionName: String = "1.0",
    val cacheMessage: String? = null,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settingsRepository: SettingsRepository,
    accountRepository: AccountRepository,
) : MonolithViewModel() {
    private val cacheMessage = MutableStateFlow<String?>(null)

    val uiState = combine(
        settingsRepository.settings,
        accountRepository.observeActive(),
        cacheMessage,
    ) { settings, accounts, message ->
        val version = try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.0"
        } catch (_: Exception) {
            "1.0"
        }
        SettingsUiState(
            loading = false,
            settings = settings,
            accounts = accounts,
            appVersionName = version,
            cacheMessage = message,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SettingsUiState())

    fun setHideBalances(hidden: Boolean) {
        viewModelScope.launch { settingsRepository.setHideBalances(hidden) }
    }

    fun setDefaultAccount(accountId: Long?) {
        viewModelScope.launch { settingsRepository.setDefaultAccount(accountId) }
    }

    fun setDefaultTransactionType(typeName: String) {
        viewModelScope.launch { settingsRepository.setDefaultTransactionType(typeName) }
    }

    fun clearCache() {
        viewModelScope.launch {
            val cacheDir = context.cacheDir
            cacheDir.listFiles()?.forEach { it.deleteRecursively() }
            cacheMessage.value = "Temporary cache cleared. Financial records and attachments are untouched."
        }
    }
}
