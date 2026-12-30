package com.monolith.finance.core.backup

import com.monolith.finance.data.local.entity.AccountEntity
import com.monolith.finance.data.local.entity.AttachmentEntity
import com.monolith.finance.data.local.entity.CategoryEntity
import com.monolith.finance.data.local.entity.GoalEntity
import com.monolith.finance.data.local.entity.GoalFundingEntryEntity
import com.monolith.finance.data.local.entity.GoalTrackingEntryEntity
import com.monolith.finance.data.local.entity.ImportRecordEntity
import com.monolith.finance.data.local.entity.LedgerEntryEntity
import com.monolith.finance.data.local.entity.LoanEntity
import com.monolith.finance.data.local.entity.PaymentInstrumentEntity
import com.monolith.finance.data.local.entity.SubscriptionEntity
import com.monolith.finance.data.local.entity.SubscriptionOccurrenceEntity
import com.monolith.finance.data.local.entity.TransferGroupEntity
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.security.GeneralSecurityException
import java.security.SecureRandom
import java.security.Security
import java.util.Arrays
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

class BackupException(message: String, cause: Throwable? = null) : Exception(message, cause)

data class AttachmentBackup(
    val entity: AttachmentEntity,
    val content: ByteArray?,
)

data class BackupPayload(
    val accounts: List<AccountEntity> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
    val instruments: List<PaymentInstrumentEntity> = emptyList(),
    val loans: List<LoanEntity> = emptyList(),
    val goals: List<GoalEntity> = emptyList(),
    val goalTracking: List<GoalTrackingEntryEntity> = emptyList(),
    val transferGroups: List<TransferGroupEntity> = emptyList(),
    val subscriptions: List<SubscriptionEntity> = emptyList(),
    val occurrences: List<SubscriptionOccurrenceEntity> = emptyList(),
    val ledgerEntries: List<LedgerEntryEntity> = emptyList(),
    val goalFunding: List<GoalFundingEntryEntity> = emptyList(),
    val importRecords: List<ImportRecordEntity> = emptyList(),
    val attachments: List<AttachmentBackup> = emptyList(),
)

data class BackupHeader(
    val formatVersion: Int,
    val databaseSchemaVersion: Int,
    val appVersionName: String,
    val createdAt: Long,
    val iterations: Int,
    val salt: ByteArray,
    val iv: ByteArray,
)

data class DecodedBackup(
    val header: BackupHeader,
    val payload: BackupPayload,
)

object BackupCodec {
    private const val MAGIC = "MONOLITH_BACKUP"
    const val FORMAT_VERSION = 1
    const val CURRENT_SCHEMA_VERSION = 1
    private const val ITERATIONS = 120_000
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val TAG_BITS = 128

    fun encode(
        payload: BackupPayload,
        passphrase: CharArray,
        appVersionName: String,
        databaseSchemaVersion: Int = CURRENT_SCHEMA_VERSION,
        createdAt: Long = System.currentTimeMillis(),
    ): ByteArray {
        if (passphrase.isEmpty()) throw BackupException("Backup passphrase cannot be empty")
        val payloadBytes = serializePayload(payload)
        val salt = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
        val iv = ByteArray(IV_BYTES).also { SecureRandom().nextBytes(it) }
        val headerBytes = buildHeader(
            header = BackupHeader(
                formatVersion = FORMAT_VERSION,
                databaseSchemaVersion = databaseSchemaVersion,
                appVersionName = appVersionName,
                createdAt = createdAt,
                iterations = ITERATIONS,
                salt = salt,
                iv = iv,
            ),
        )
        val keyBytes = deriveKey(passphrase, salt, ITERATIONS)
        try {
            val cipher = newCipher()
            cipher.init(
                Cipher.ENCRYPT_MODE,
                SecretKeySpec(keyBytes, "AES"),
                GCMParameterSpec(TAG_BITS, iv),
            )
            cipher.updateAAD(headerBytes)
            val cipherBytes = cipher.doFinal(payloadBytes)
            val output = ByteArrayOutputStream()
            DataOutputStream(output).use { out ->
                out.writeInt(headerBytes.size)
                out.write(headerBytes)
                out.write(cipherBytes)
            }
            return output.toByteArray()
        } catch (e: GeneralSecurityException) {
            throw BackupException("Unable to encrypt backup", e)
        } finally {
            Arrays.fill(keyBytes, 0)
            Arrays.fill(passphrase, '\u0000')
        }
    }

    fun decode(
        bytes: ByteArray,
        passphrase: CharArray,
        supportedSchemaVersion: Int = CURRENT_SCHEMA_VERSION,
    ): DecodedBackup {
        if (bytes.isEmpty()) throw BackupException("Backup file is empty")
        val parsed = parseContainer(bytes)
        val headerBytes = parsed.first
        val cipherBytes = parsed.second
        val header = parseHeader(headerBytes)
        if (header.formatVersion != FORMAT_VERSION) {
            throw BackupException("Unsupported backup format version ${header.formatVersion}")
        }
        if (header.databaseSchemaVersion != supportedSchemaVersion) {
            throw BackupException(
                "Unsupported backup schema version ${header.databaseSchemaVersion}. This app supports schema version $supportedSchemaVersion."
            )
        }
        if (passphrase.isEmpty()) throw BackupException("Enter the backup passphrase")
        val keyBytes = deriveKey(passphrase, header.salt, header.iterations)
        try {
            val cipher = newCipher()
            cipher.init(
                Cipher.DECRYPT_MODE,
                SecretKeySpec(keyBytes, "AES"),
                GCMParameterSpec(TAG_BITS, header.iv),
            )
            cipher.updateAAD(headerBytes)
            val payloadBytes = try {
                cipher.doFinal(cipherBytes)
            } catch (e: AEADBadTagException) {
                throw BackupException("Incorrect passphrase or corrupted backup", e)
            } catch (e: GeneralSecurityException) {
                throw BackupException("Unable to decrypt backup", e)
            }
            val payload = try {
                deserializePayload(payloadBytes)
            } catch (e: IOException) {
                throw BackupException("Backup data is corrupted", e)
            } catch (e: IllegalArgumentException) {
                throw BackupException("Backup data is corrupted", e)
            }
            return DecodedBackup(header, payload)
        } finally {
            Arrays.fill(keyBytes, 0)
            Arrays.fill(passphrase, '\u0000')
        }
    }

    fun inspectHeader(bytes: ByteArray): BackupHeader {
        val (headerBytes, _) = parseContainer(bytes)
        return parseHeader(headerBytes)
    }

    private fun parseContainer(bytes: ByteArray): Pair<ByteArray, ByteArray> {
        return try {
            DataInputStream(ByteArrayInputStream(bytes)).use { input ->
                val headerLength = input.readInt()
                if (headerLength <= 0 || headerLength > bytes.size - 8) {
                    throw BackupException("Corrupted backup file")
                }
                val headerBytes = ByteArray(headerLength)
                input.readFully(headerBytes)
                val remaining = ByteArrayInputStream(bytes, 4 + headerLength, bytes.size - 4 - headerLength).readBytes()
                if (remaining.isEmpty()) throw BackupException("Corrupted backup file")
                headerBytes to remaining
            }
        } catch (e: IOException) {
            throw BackupException("Corrupted backup file", e)
        }
    }

    private fun buildHeader(header: BackupHeader): ByteArray {
        val baos = ByteArrayOutputStream()
        DataOutputStream(baos).use { out ->
            out.writeString(MAGIC)
            out.writeInt(header.formatVersion)
            out.writeInt(header.databaseSchemaVersion)
            out.writeString(header.appVersionName)
            out.writeLong(header.createdAt)
            out.writeInt(header.iterations)
            out.writeByteArray(header.salt)
            out.writeByteArray(header.iv)
        }
        return baos.toByteArray()
    }

    private fun parseHeader(headerBytes: ByteArray): BackupHeader {
        return try {
            DataInputStream(ByteArrayInputStream(headerBytes)).use { input ->
                val magic = input.readString()
                if (magic != MAGIC) throw BackupException("Not a Monolith backup file")
                val formatVersion = input.readInt()
                val schemaVersion = input.readInt()
                val appVersion = input.readString()
                val createdAt = input.readLong()
                val iterations = input.readInt()
                if (iterations !in 1_000..1_000_000) throw BackupException("Corrupted backup header")
                val salt = input.readByteArray()
                val iv = input.readByteArray()
                if (salt.size != SALT_BYTES || iv.size != IV_BYTES) throw BackupException("Corrupted backup header")
                BackupHeader(formatVersion, schemaVersion, appVersion, createdAt, iterations, salt, iv)
            }
        } catch (e: IOException) {
            throw BackupException("Corrupted backup header", e)
        }
    }

    private fun deriveKey(passphrase: CharArray, salt: ByteArray, iterations: Int): ByteArray {
        return try {
            val spec = PBEKeySpec(passphrase, salt, iterations, 256)
            val factory = newKeyFactory()
            factory.generateSecret(spec).encoded
        } catch (e: GeneralSecurityException) {
            throw BackupException("Unable to derive backup key", e)
        }
    }

    /**
     * Android exposes its AES/GCM provider through the platform default.
     * Prefer JDK's SunJCE when available (JVM/Robolectric test environments) to avoid
     * unrelated provider jar-verification failures on newer JDKs.
     */
    private fun newCipher(): Cipher {
        val provider = Security.getProvider("SunJCE")
        return if (provider != null) {
            Cipher.getInstance("AES/GCM/NoPadding", provider)
        } else {
            Cipher.getInstance("AES/GCM/NoPadding")
        }
    }

    private fun newKeyFactory(): SecretKeyFactory {
        val provider = Security.getProvider("SunJCE")
        return if (provider != null) {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256", provider)
        } else {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        }
    }

    private fun serializePayload(payload: BackupPayload): ByteArray {
        val baos = ByteArrayOutputStream()
        DataOutputStream(baos).use { out ->
            out.writeInt(payload.accounts.size)
            payload.accounts.forEach { out.writeAccount(it) }
            out.writeInt(payload.categories.size)
            payload.categories.forEach { out.writeCategory(it) }
            out.writeInt(payload.instruments.size)
            payload.instruments.forEach { out.writeInstrument(it) }
            out.writeInt(payload.loans.size)
            payload.loans.forEach { out.writeLoan(it) }
            out.writeInt(payload.goals.size)
            payload.goals.forEach { out.writeGoal(it) }
            out.writeInt(payload.goalTracking.size)
            payload.goalTracking.forEach { out.writeGoalTracking(it) }
            out.writeInt(payload.transferGroups.size)
            payload.transferGroups.forEach { out.writeTransferGroup(it) }
            out.writeInt(payload.subscriptions.size)
            payload.subscriptions.forEach { out.writeSubscription(it) }
            out.writeInt(payload.occurrences.size)
            payload.occurrences.forEach { out.writeOccurrence(it) }
            out.writeInt(payload.ledgerEntries.size)
            payload.ledgerEntries.forEach { out.writeLedgerEntry(it) }
            out.writeInt(payload.goalFunding.size)
            payload.goalFunding.forEach { out.writeGoalFunding(it) }
            out.writeInt(payload.importRecords.size)
            payload.importRecords.forEach { out.writeImportRecord(it) }
            out.writeInt(payload.attachments.size)
            payload.attachments.forEach { attachment ->
                out.writeAttachment(attachment.entity)
                if (attachment.content != null) {
                    out.writeBoolean(true)
                    out.writeByteArray(attachment.content)
                } else {
                    out.writeBoolean(false)
                }
            }
        }
        return baos.toByteArray()
    }

    private fun deserializePayload(bytes: ByteArray): BackupPayload {
        DataInputStream(ByteArrayInputStream(bytes)).use { input ->
            val accounts = List(input.readCount()) { input.readAccount() }
            val categories = List(input.readCount()) { input.readCategory() }
            val instruments = List(input.readCount()) { input.readInstrument() }
            val loans = List(input.readCount()) { input.readLoan() }
            val goals = List(input.readCount()) { input.readGoal() }
            val tracking = List(input.readCount()) { input.readGoalTracking() }
            val transferGroups = List(input.readCount()) { input.readTransferGroup() }
            val subscriptions = List(input.readCount()) { input.readSubscription() }
            val occurrences = List(input.readCount()) { input.readOccurrence() }
            val ledger = List(input.readCount()) { input.readLedgerEntry() }
            val funding = List(input.readCount()) { input.readGoalFunding() }
            val imports = List(input.readCount()) { input.readImportRecord() }
            val attachments = List(input.readCount()) {
                val entity = input.readAttachment()
                val hasContent = input.readBoolean()
                val content = if (hasContent) input.readByteArray() else null
                AttachmentBackup(entity, content)
            }
            if (input.available() != 0) throw IOException("Unexpected trailing backup data")
            return BackupPayload(
                accounts = accounts,
                categories = categories,
                instruments = instruments,
                loans = loans,
                goals = goals,
                goalTracking = tracking,
                transferGroups = transferGroups,
                subscriptions = subscriptions,
                occurrences = occurrences,
                ledgerEntries = ledger,
                goalFunding = funding,
                importRecords = imports,
                attachments = attachments,
            )
        }
    }

    private fun DataInputStream.readCount(): Int {
        val count = readInt()
        if (count < 0 || count > 5_000_000) throw IOException("Invalid list size")
        return count
    }

    private fun DataOutputStream.writeString(value: String) {
        val bytes = value.toByteArray(StandardCharsets.UTF_8)
        writeInt(bytes.size)
        write(bytes)
    }

    private fun DataInputStream.readString(): String {
        val length = readInt()
        if (length < 0 || length > 10_000_000) throw IOException("Invalid string length")
        val bytes = ByteArray(length)
        readFully(bytes)
        return String(bytes, StandardCharsets.UTF_8)
    }

    private fun DataOutputStream.writeNullableString(value: String?) {
        if (value == null) {
            writeBoolean(false)
        } else {
            writeBoolean(true)
            writeString(value)
        }
    }

    private fun DataInputStream.readNullableString(): String? =
        if (readBoolean()) readString() else null

    private fun DataOutputStream.writeNullableLong(value: Long?) {
        if (value == null) {
            writeBoolean(false)
        } else {
            writeBoolean(true)
            writeLong(value)
        }
    }

    private fun DataInputStream.readNullableLong(): Long? =
        if (readBoolean()) readLong() else null

    private fun DataOutputStream.writeNullableInt(value: Int?) {
        if (value == null) {
            writeBoolean(false)
        } else {
            writeBoolean(true)
            writeInt(value)
        }
    }

    private fun DataInputStream.readNullableInt(): Int? =
        if (readBoolean()) readInt() else null

    private fun DataOutputStream.writeByteArray(bytes: ByteArray) {
        writeInt(bytes.size)
        write(bytes)
    }

    private fun DataInputStream.readByteArray(): ByteArray {
        val length = readInt()
        if (length < 0 || length > 200_000_000) throw IOException("Invalid byte array length")
        val bytes = ByteArray(length)
        readFully(bytes)
        return bytes
    }

    private fun DataOutputStream.writeAccount(e: AccountEntity) {
        writeLong(e.id); writeString(e.name); writeString(e.institution); writeString(e.type)
        writeLong(e.openingBalancePaise); writeNullableString(e.last4)
        writeNullableLong(e.creditLimitPaise); writeNullableLong(e.dueDateEpochDay)
        writeNullableLong(e.archivedAt); writeLong(e.createdAt); writeInt(e.sortOrder)
    }

    private fun DataInputStream.readAccount() = AccountEntity(
        id = readLong(), name = readString(), institution = readString(), type = readString(),
        openingBalancePaise = readLong(), last4 = readNullableString(),
        creditLimitPaise = readNullableLong(), dueDateEpochDay = readNullableLong(),
        archivedAt = readNullableLong(), createdAt = readLong(), sortOrder = readInt(),
    )

    private fun DataOutputStream.writeCategory(e: CategoryEntity) {
        writeLong(e.id); writeString(e.name); writeString(e.kind); writeNullableString(e.icon)
        writeNullableString(e.color); writeNullableLong(e.archivedAt); writeInt(e.sortOrder)
    }

    private fun DataInputStream.readCategory() = CategoryEntity(
        id = readLong(), name = readString(), kind = readString(), icon = readNullableString(),
        color = readNullableString(), archivedAt = readNullableLong(), sortOrder = readInt(),
    )

    private fun DataOutputStream.writeInstrument(e: PaymentInstrumentEntity) {
        writeLong(e.id); writeString(e.name); writeString(e.type); writeLong(e.linkedAccountId)
        writeNullableString(e.last4); writeNullableString(e.network); writeNullableString(e.notes)
        writeNullableLong(e.archivedAt); writeLong(e.createdAt)
    }

    private fun DataInputStream.readInstrument() = PaymentInstrumentEntity(
        id = readLong(), name = readString(), type = readString(), linkedAccountId = readLong(),
        last4 = readNullableString(), network = readNullableString(), notes = readNullableString(),
        archivedAt = readNullableLong(), createdAt = readLong(),
    )

    private fun DataOutputStream.writeLoan(e: LoanEntity) {
        writeLong(e.id); writeString(e.personName); writeString(e.direction); writeLong(e.principalPaise)
        writeNullableInt(e.interestRateBps); writeLong(e.startDateEpochDay); writeNullableLong(e.dueDateEpochDay)
        writeString(e.status); writeNullableString(e.notes); writeNullableLong(e.archivedAt); writeLong(e.createdAt)
    }

    private fun DataInputStream.readLoan() = LoanEntity(
        id = readLong(), personName = readString(), direction = readString(), principalPaise = readLong(),
        interestRateBps = readNullableInt(), startDateEpochDay = readLong(), dueDateEpochDay = readNullableLong(),
        status = readString(), notes = readNullableString(), archivedAt = readNullableLong(), createdAt = readLong(),
    )

    private fun DataOutputStream.writeGoal(e: GoalEntity) {
        writeLong(e.id); writeString(e.type); writeString(e.name); writeLong(e.targetPaise)
        writeLong(e.startDateEpochDay); writeNullableLong(e.endDateEpochDay); writeNullableLong(e.categoryId)
        writeNullableLong(e.linkedAccountId); writeString(e.status); writeNullableString(e.description)
        writeLong(e.createdAt); writeNullableLong(e.archivedAt)
    }

    private fun DataInputStream.readGoal() = GoalEntity(
        id = readLong(), type = readString(), name = readString(), targetPaise = readLong(),
        startDateEpochDay = readLong(), endDateEpochDay = readNullableLong(), categoryId = readNullableLong(),
        linkedAccountId = readNullableLong(), status = readString(), description = readNullableString(),
        createdAt = readLong(), archivedAt = readNullableLong(),
    )

    private fun DataOutputStream.writeGoalTracking(e: GoalTrackingEntryEntity) {
        writeLong(e.id); writeLong(e.goalId); writeLong(e.deltaPaise); writeLong(e.dateEpochDay)
        writeNullableString(e.note); writeLong(e.createdAt)
    }

    private fun DataInputStream.readGoalTracking() = GoalTrackingEntryEntity(
        id = readLong(), goalId = readLong(), deltaPaise = readLong(), dateEpochDay = readLong(),
        note = readNullableString(), createdAt = readLong(),
    )

    private fun DataOutputStream.writeTransferGroup(e: TransferGroupEntity) {
        writeString(e.id); writeLong(e.fromAccountId); writeLong(e.toAccountId)
        writeLong(e.dateEpochDay); writeNullableString(e.note); writeLong(e.createdAt)
    }

    private fun DataInputStream.readTransferGroup() = TransferGroupEntity(
        id = readString(), fromAccountId = readLong(), toAccountId = readLong(),
        dateEpochDay = readLong(), note = readNullableString(), createdAt = readLong(),
    )

    private fun DataOutputStream.writeSubscription(e: SubscriptionEntity) {
        writeLong(e.id); writeString(e.name); writeNullableString(e.provider); writeLong(e.amountPaise)
        writeString(e.billingCycle); writeString(e.intervalUnit); writeInt(e.intervalCount)
        writeLong(e.startDateEpochDay); writeLong(e.categoryId); writeNullableLong(e.accountId)
        writeNullableLong(e.instrumentId); writeString(e.status); writeInt(e.reminderDaysBefore)
        writeBoolean(e.autoRenew); writeNullableLong(e.trialEndDateEpochDay); writeNullableString(e.notes)
        writeLong(e.createdAt); writeNullableLong(e.archivedAt)
    }

    private fun DataInputStream.readSubscription() = SubscriptionEntity(
        id = readLong(), name = readString(), provider = readNullableString(), amountPaise = readLong(),
        billingCycle = readString(), intervalUnit = readString(), intervalCount = readInt(),
        startDateEpochDay = readLong(), categoryId = readLong(), accountId = readNullableLong(),
        instrumentId = readNullableLong(), status = readString(), reminderDaysBefore = readInt(),
        autoRenew = readBoolean(), trialEndDateEpochDay = readNullableLong(), notes = readNullableString(),
        createdAt = readLong(), archivedAt = readNullableLong(),
    )

    private fun DataOutputStream.writeOccurrence(e: SubscriptionOccurrenceEntity) {
        writeLong(e.id); writeLong(e.subscriptionId); writeLong(e.dueDateEpochDay); writeLong(e.amountPaise)
        writeString(e.status); writeNullableLong(e.confirmedEntryId); writeNullableLong(e.confirmedAt); writeLong(e.createdAt)
    }

    private fun DataInputStream.readOccurrence() = SubscriptionOccurrenceEntity(
        id = readLong(), subscriptionId = readLong(), dueDateEpochDay = readLong(), amountPaise = readLong(),
        status = readString(), confirmedEntryId = readNullableLong(), confirmedAt = readNullableLong(), createdAt = readLong(),
    )

    private fun DataOutputStream.writeLedgerEntry(e: LedgerEntryEntity) {
        writeLong(e.id); writeLong(e.accountId); writeString(e.kind); writeLong(e.amountPaise)
        writeLong(e.dateEpochDay); writeLong(e.createdAt); writeNullableLong(e.categoryId)
        writeNullableString(e.groupId); writeNullableLong(e.loanId); writeNullableLong(e.refundOfEntryId)
        writeNullableLong(e.instrumentId); writeNullableLong(e.importId); writeNullableString(e.description)
        writeNullableString(e.note)
    }

    private fun DataInputStream.readLedgerEntry() = LedgerEntryEntity(
        id = readLong(), accountId = readLong(), kind = readString(), amountPaise = readLong(),
        dateEpochDay = readLong(), createdAt = readLong(), categoryId = readNullableLong(),
        groupId = readNullableString(), loanId = readNullableLong(), refundOfEntryId = readNullableLong(),
        instrumentId = readNullableLong(), importId = readNullableLong(), description = readNullableString(),
        note = readNullableString(),
    )

    private fun DataOutputStream.writeGoalFunding(e: GoalFundingEntryEntity) {
        writeLong(e.id); writeLong(e.goalId); writeLong(e.accountId); writeString(e.transferGroupId)
        writeLong(e.ledgerEntryId); writeLong(e.deltaPaise); writeLong(e.dateEpochDay)
        writeNullableString(e.note); writeLong(e.createdAt)
    }

    private fun DataInputStream.readGoalFunding() = GoalFundingEntryEntity(
        id = readLong(), goalId = readLong(), accountId = readLong(), transferGroupId = readString(),
        ledgerEntryId = readLong(), deltaPaise = readLong(), dateEpochDay = readLong(),
        note = readNullableString(), createdAt = readLong(),
    )

    private fun DataOutputStream.writeImportRecord(e: ImportRecordEntity) {
        writeLong(e.id); writeString(e.fileName); writeNullableString(e.sourceType); writeString(e.status)
        writeLong(e.importedAt); writeNullableLong(e.accountId); writeInt(e.rowCount); writeInt(e.importedCount)
        writeInt(e.skippedCount); writeLong(e.totalIncomePaise); writeLong(e.totalExpensePaise)
        writeNullableString(e.fileHash); writeNullableString(e.notes)
    }

    private fun DataInputStream.readImportRecord() = ImportRecordEntity(
        id = readLong(), fileName = readString(), sourceType = readNullableString(), status = readString(),
        importedAt = readLong(), accountId = readNullableLong(), rowCount = readInt(), importedCount = readInt(),
        skippedCount = readInt(), totalIncomePaise = readLong(), totalExpensePaise = readLong(),
        fileHash = readNullableString(), notes = readNullableString(),
    )

    private fun DataOutputStream.writeAttachment(e: AttachmentEntity) {
        writeLong(e.id); writeString(e.localFilePath); writeString(e.mimeType); writeString(e.sha256)
        writeLong(e.sizeBytes); writeLong(e.createdAt); writeNullableString(e.originalFileName)
        writeNullableLong(e.linkedEntryId); writeNullableLong(e.linkedImportId)
    }

    private fun DataInputStream.readAttachment() = AttachmentEntity(
        id = readLong(), localFilePath = readString(), mimeType = readString(), sha256 = readString(),
        sizeBytes = readLong(), createdAt = readLong(), originalFileName = readNullableString(),
        linkedEntryId = readNullableLong(), linkedImportId = readNullableLong(),
    )
}
