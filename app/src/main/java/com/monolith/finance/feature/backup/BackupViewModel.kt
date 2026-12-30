package com.monolith.finance.feature.backup

import android.content.Context
import android.net.Uri
import androidx.lifecycle.viewModelScope
import com.monolith.finance.core.common.MonolithViewModel
import com.monolith.finance.domain.model.DomainException
import com.monolith.finance.domain.repository.BackupFileInfo
import com.monolith.finance.domain.repository.BackupRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
class BackupViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val backupRepository: BackupRepository,
) : MonolithViewModel() {
    private val _backups = MutableStateFlow<List<BackupFileInfo>>(emptyList())
    val backups: StateFlow<List<BackupFileInfo>> = _backups.asStateFlow()

    private val _loading = MutableStateFlow(true)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    init {
        viewModelScope.launch { _loading.value = false }
        launchAction { _backups.value = backupRepository.listLocalBackups() }
    }

    private suspend fun refresh() {
        _backups.value = backupRepository.listLocalBackups()
    }

    fun createBackup(passphrase: CharArray) {
        launchAction {
            try {
                if (passphrase.isEmpty()) throw DomainException("Enter a passphrase to encrypt the backup")
                backupRepository.createLocalBackup(passphrase)
                refresh()
            } finally {
                passphrase.fill('\u0000')
            }
        }
    }

    fun restoreLocal(name: String, passphrase: CharArray) {
        launchAction {
            try {
                if (passphrase.isEmpty()) throw DomainException("Enter the backup passphrase")
                backupRepository.restoreLocalBackup(name, passphrase)
            } finally {
                passphrase.fill('\u0000')
            }
        }
    }

    fun deleteLocal(name: String) {
        launchAction {
            backupRepository.deleteLocalBackup(name)
            refresh()
        }
    }

    fun importFileAndRestore(uri: Uri, passphrase: CharArray) {
        launchAction {
            try {
                if (passphrase.isEmpty()) throw DomainException("Enter the backup passphrase")
                val bytes = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: throw DomainException("Unable to open the selected backup file")
                }
                if (bytes.isEmpty()) throw DomainException("The backup file is empty")
                backupRepository.restoreBackupBytes(bytes, passphrase)
            } finally {
                passphrase.fill('\u0000')
            }
        }
    }

    fun exportLocalToUri(name: String, uri: Uri) {
        launchAction {
            val bytes = backupRepository.readLocalBackup(name) ?: throw DomainException("Backup file not found")
            withContext(Dispatchers.IO) {
                context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                    ?: throw DomainException("Unable to write the export file")
            }
        }
    }
}
