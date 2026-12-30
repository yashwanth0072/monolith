package com.monolith.finance.data.repository

import android.content.Context
import androidx.room.withTransaction
import com.monolith.finance.core.backup.AttachmentBackup
import com.monolith.finance.core.backup.BackupCodec
import com.monolith.finance.core.backup.BackupException
import com.monolith.finance.core.backup.BackupPayload
import com.monolith.finance.core.storage.AttachmentStore
import com.monolith.finance.data.local.MonolithDatabase
import com.monolith.finance.data.local.entity.AttachmentEntity
import com.monolith.finance.domain.model.DomainException
import com.monolith.finance.domain.repository.BackupFileInfo
import com.monolith.finance.domain.repository.BackupRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BackupRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val database: MonolithDatabase,
    private val attachmentStore: AttachmentStore,
) : BackupRepository {

    private fun backupsDir(): File {
        val dir = File(context.noBackupFilesDir, "backups")
        if (!dir.exists() && !dir.mkdirs()) throw DomainException("Unable to create backup directory")
        return dir
    }

    private fun resolveBackupFile(name: String): File {
        if (name.isBlank() || name.contains('/') || name.contains('\\') || name.startsWith(".")) {
            throw DomainException("Invalid backup file name")
        }
        val dir = backupsDir()
        val file = File(dir, name)
        if (!file.canonicalFile.parentFile?.equals(dir.canonicalFile)!!) {
            throw DomainException("Invalid backup file path")
        }
        return file
    }

    private fun appVersionName(): String = try {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.0"
    } catch (_: Exception) {
        "1.0"
    }

    private suspend fun collectPayload(): BackupPayload {
        val attachments = database.attachmentDao().getAll().map { entity ->
            AttachmentBackup(entity, attachmentStore.readBytes(entity.localFilePath))
        }
        return BackupPayload(
            accounts = database.accountDao().getAll(),
            categories = database.categoryDao().getAll(),
            instruments = database.instrumentDao().getAll(),
            loans = database.loanDao().getAll(),
            goals = database.goalDao().getGoals(),
            goalTracking = database.goalDao().getAllTracking(),
            transferGroups = database.transferGroupDao().getAll(),
            subscriptions = database.subscriptionDao().getAll(),
            occurrences = database.subscriptionDao().getAllOccurrences(),
            ledgerEntries = database.ledgerDao().getAll(),
            goalFunding = database.goalDao().getAllFunding(),
            importRecords = database.importDao().getAll(),
            attachments = attachments,
        )
    }

    override suspend fun createBackupBytes(passphrase: CharArray): ByteArray {
        if (passphrase.isEmpty()) throw DomainException("Enter a passphrase to encrypt the backup")
        return try {
            val payload = collectPayload()
            withContext(Dispatchers.Default) {
                BackupCodec.encode(
                    payload = payload,
                    passphrase = passphrase.copyOf(),
                    appVersionName = appVersionName(),
                    databaseSchemaVersion = MonolithDatabase.CURRENT_SCHEMA_VERSION,
                )
            }
        } catch (e: BackupException) {
            throw DomainException(e.message ?: "Unable to create backup")
        }
    }

    override suspend fun createLocalBackup(passphrase: CharArray): BackupFileInfo {
        val bytes = createBackupBytes(passphrase)
        val dir = backupsDir()
        val name = "backup-${System.currentTimeMillis()}.mtb"
        val file = File(dir, name)
        return withContext(Dispatchers.IO) {
            try {
                file.writeBytes(bytes)
            } catch (e: IOException) {
                throw DomainException("Unable to write backup file")
            }
            BackupFileInfo(name = name, sizeBytes = file.length(), lastModified = file.lastModified())
        }
    }

    override suspend fun listLocalBackups(): List<BackupFileInfo> = withContext(Dispatchers.IO) {
        backupsDir().listFiles { file -> file.isFile && file.name.endsWith(".mtb") && !file.name.startsWith(".") }
            ?.sortedByDescending { it.lastModified() }
            ?.map { BackupFileInfo(it.name, it.length(), it.lastModified()) }
            .orEmpty()
    }

    override suspend fun readLocalBackup(name: String): ByteArray? = withContext(Dispatchers.IO) {
        val file = resolveBackupFile(name)
        if (!file.exists()) null else file.readBytes()
    }

    override suspend fun deleteLocalBackup(name: String) {
        withContext(Dispatchers.IO) {
            val file = resolveBackupFile(name)
            if (file.exists() && !file.delete()) throw DomainException("Unable to delete backup file")
        }
    }

    override suspend fun restoreLocalBackup(name: String, passphrase: CharArray) {
        val bytes = readLocalBackup(name) ?: throw DomainException("Backup file not found")
        restoreBackupBytes(bytes, passphrase)
    }

    override suspend fun restoreBackupBytes(bytes: ByteArray, passphrase: CharArray) {
        val decoded = try {
            withContext(Dispatchers.Default) {
                BackupCodec.decode(
                    bytes = bytes,
                    passphrase = passphrase.copyOf(),
                    supportedSchemaVersion = MonolithDatabase.CURRENT_SCHEMA_VERSION,
                )
            }
        } catch (e: BackupException) {
            throw DomainException(e.message ?: "Unable to read backup")
        }
        val payload = decoded.payload
        validatePayload(payload)

        val writtenPaths = mutableListOf<String>()
        try {
            withContext(Dispatchers.IO) {
                payload.attachments.forEach { attachment ->
                    val content = attachment.content ?: return@forEach
                    if (!attachmentStore.writeBytesForBackup(attachment.entity.localFilePath, content)) {
                        throw DomainException("Unable to restore attachment file ${attachment.entity.originalFileName ?: ""}")
                    }
                    writtenPaths.add(attachment.entity.localFilePath)
                }
            }
            database.withTransaction { replaceAll(payload) }
        } catch (e: BackupException) {
            writtenPaths.forEach { attachmentStore.delete(it) }
            throw DomainException(e.message ?: "Unable to restore backup")
        } catch (e: DomainException) {
            writtenPaths.forEach { attachmentStore.delete(it) }
            throw e
        } catch (e: Exception) {
            writtenPaths.forEach { attachmentStore.delete(it) }
            throw DomainException("Restore failed; existing data was preserved")
        }

        val referenced = payload.attachments.map { it.entity.localFilePath }.toSet()
        withContext(Dispatchers.IO) { attachmentStore.cleanupOrphans(referenced) }
    }

    private suspend fun replaceAll(payload: BackupPayload) {
        val db = database.openHelper.writableDatabase
        db.execSQL("PRAGMA defer_foreign_keys = ON")
        val tablesToClear = listOf(
            "attachments",
            "goal_funding_entries",
            "goal_tracking_entries",
            "subscription_occurrences",
            "ledger_entries",
            "transfer_groups",
            "subscriptions",
            "goals",
            "loans",
            "payment_instruments",
            "import_records",
            "accounts",
            "categories",
        )
        tablesToClear.forEach { db.execSQL("DELETE FROM $it") }

        payload.categories.forEach { database.categoryDao().insert(it) }
        payload.accounts.forEach { database.accountDao().insert(it) }
        payload.importRecords.forEach { database.importDao().insert(it) }
        payload.instruments.forEach { database.instrumentDao().insert(it) }
        payload.loans.forEach { database.loanDao().insert(it) }
        payload.goals.forEach { database.goalDao().insertGoal(it) }
        payload.transferGroups.forEach { database.transferGroupDao().insert(it) }
        payload.subscriptions.forEach { database.subscriptionDao().insert(it) }
        val sortedEntries = payload.ledgerEntries.sortedWith(
            compareBy<com.monolith.finance.data.local.entity.LedgerEntryEntity> { it.refundOfEntryId != null }.thenBy { it.id },
        )
        sortedEntries.forEach { database.ledgerDao().insert(it) }
        payload.occurrences.forEach { database.subscriptionDao().insertOccurrenceStrict(it) }
        payload.goalTracking.forEach { database.goalDao().insertTracking(it) }
        payload.goalFunding.forEach { database.goalDao().insertFunding(it) }
        payload.attachments.forEach { database.attachmentDao().insert(it.entity) }
    }

    private fun validatePayload(payload: BackupPayload) {
        val accountIds = payload.accounts.map { it.id }.toHashSet()
        val categoryIds = payload.categories.map { it.id }.toHashSet()
        val instrumentIds = payload.instruments.map { it.id }.toHashSet()
        val loanIds = payload.loans.map { it.id }.toHashSet()
        val goalIds = payload.goals.map { it.id }.toHashSet()
        val groupIds = payload.transferGroups.map { it.id }.toHashSet()
        val subscriptionIds = payload.subscriptions.map { it.id }.toHashSet()
        val importIds = payload.importRecords.map { it.id }.toHashSet()
        val entryIds = payload.ledgerEntries.map { it.id }.toHashSet()

        fun fail(message: String): Nothing = throw DomainException("Backup data is invalid: $message")

        payload.accounts.forEach { if (it.id <= 0L) fail("invalid account id") }
        payload.instruments.forEach { if (it.linkedAccountId !in accountIds) fail("instrument references a missing account") }
        payload.loans.forEach { if (it.id <= 0L) fail("invalid loan id") }
        payload.goals.forEach { goal ->
            goal.categoryId?.let { if (it !in categoryIds) fail("goal references a missing category") }
            goal.linkedAccountId?.let { if (it !in accountIds) fail("goal references a missing account") }
        }
        payload.importRecords.forEach { record ->
            record.accountId?.let { if (it !in accountIds) fail("import record references a missing account") }
        }
        payload.transferGroups.forEach { group ->
            if (group.fromAccountId !in accountIds || group.toAccountId !in accountIds) {
                fail("transfer references a missing account")
            }
        }
        payload.subscriptions.forEach { sub ->
            if (sub.categoryId !in categoryIds) fail("subscription references a missing category")
            sub.accountId?.let { if (it !in accountIds) fail("subscription references a missing account") }
            sub.instrumentId?.let { if (it !in instrumentIds) fail("subscription references a missing instrument") }
        }
        payload.ledgerEntries.forEach { entry ->
            if (entry.accountId !in accountIds) fail("transaction references a missing account")
            entry.categoryId?.let { if (it !in categoryIds) fail("transaction references a missing category") }
            entry.groupId?.let {
                if ((entry.kind == "TRANSFER_IN" || entry.kind == "TRANSFER_OUT") && it !in groupIds) {
                    fail("transaction references a missing transfer group")
                }
            }
            entry.loanId?.let { if (it !in loanIds) fail("transaction references a missing loan") }
            entry.refundOfEntryId?.let { if (it !in entryIds) fail("refund references a missing expense") }
            entry.instrumentId?.let { if (it !in instrumentIds) fail("transaction references a missing instrument") }
            entry.importId?.let { if (it !in importIds) fail("transaction references a missing import") }
        }
        payload.occurrences.forEach { occurrence ->
            if (occurrence.subscriptionId !in subscriptionIds) fail("occurrence references a missing subscription")
            occurrence.confirmedEntryId?.let { if (it !in entryIds) fail("occurrence references a missing transaction") }
        }
        payload.goalTracking.forEach { if (it.goalId !in goalIds) fail("goal progress references a missing goal") }
        payload.goalFunding.forEach { funding ->
            if (funding.goalId !in goalIds || funding.accountId !in accountIds ||
                funding.transferGroupId !in groupIds || funding.ledgerEntryId !in entryIds
            ) {
                fail("goal funding references a missing parent record")
            }
        }
        payload.attachments.forEach { attachment ->
            attachment.entity.linkedEntryId?.let { if (it !in entryIds) fail("attachment references a missing transaction") }
            attachment.entity.linkedImportId?.let { if (it !in importIds) fail("attachment references a missing import") }
        }
    }

    override suspend fun cleanupOrphanedAttachments() {
        val referenced = database.attachmentDao().getAll().map { it.localFilePath }.toSet()
        withContext(Dispatchers.IO) { attachmentStore.cleanupOrphans(referenced) }
    }
}
