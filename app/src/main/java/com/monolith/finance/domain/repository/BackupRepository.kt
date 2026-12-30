package com.monolith.finance.domain.repository

data class BackupFileInfo(
    val name: String,
    val sizeBytes: Long,
    val lastModified: Long,
)

interface BackupRepository {
    suspend fun createLocalBackup(passphrase: CharArray): BackupFileInfo
    suspend fun createBackupBytes(passphrase: CharArray): ByteArray
    suspend fun listLocalBackups(): List<BackupFileInfo>
    suspend fun readLocalBackup(name: String): ByteArray?
    suspend fun deleteLocalBackup(name: String)
    suspend fun restoreLocalBackup(name: String, passphrase: CharArray)
    suspend fun restoreBackupBytes(bytes: ByteArray, passphrase: CharArray)
    suspend fun cleanupOrphanedAttachments()
}
