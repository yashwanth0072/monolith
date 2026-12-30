package com.monolith.finance

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.monolith.finance.domain.model.AppSettings
import com.monolith.finance.domain.repository.BackupRepository
import com.monolith.finance.domain.repository.SettingsRepository
import com.monolith.finance.domain.repository.SubscriptionRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AppShellViewModel @Inject constructor(
    settingsRepository: SettingsRepository,
    subscriptionRepository: SubscriptionRepository,
    backupRepository: BackupRepository,
) : ViewModel() {
    val settings: StateFlow<AppSettings> = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    init {
        viewModelScope.launch {
            try {
                subscriptionRepository.ensureOccurrences()
            } catch (_: Exception) {
                // The periodic WorkManager worker retries; the UI remains usable.
            }
        }
        viewModelScope.launch {
            try {
                backupRepository.cleanupOrphanedAttachments()
            } catch (_: Exception) {
                // Orphan cleanup is a maintenance task and never blocks startup.
            }
        }
    }
}
