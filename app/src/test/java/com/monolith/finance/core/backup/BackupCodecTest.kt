package com.monolith.finance.core.backup

import com.monolith.finance.data.local.entity.AccountEntity
import com.monolith.finance.data.local.entity.CategoryEntity
import com.monolith.finance.data.local.entity.LedgerEntryEntity
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class BackupCodecTest {
    private fun samplePayload() = BackupPayload(
        accounts = listOf(
            AccountEntity(
                id = 1, name = "Main Bank", institution = "HDFC", type = "BANK",
                openingBalancePaise = 100_000, last4 = "4821", creditLimitPaise = null,
                dueDateEpochDay = null, archivedAt = null, createdAt = 1, sortOrder = 0,
            ),
        ),
        categories = listOf(
            CategoryEntity(id = 1, name = "Dining", kind = "EXPENSE", icon = null, color = null, archivedAt = null, sortOrder = 0),
        ),
        ledgerEntries = listOf(
            LedgerEntryEntity(
                id = 1, accountId = 1, kind = "EXPENSE", amountPaise = -25_000,
                dateEpochDay = 1000, createdAt = 2, categoryId = 1, groupId = null, loanId = null,
                refundOfEntryId = null, instrumentId = null, importId = null,
                description = "Lunch", note = "with team",
            ),
        ),
        attachments = listOf(
            AttachmentBackup(
                entity = com.monolith.finance.data.local.entity.AttachmentEntity(
                    id = 1, localFilePath = "attachments/receipt.png", mimeType = "image/png",
                    sha256 = "abcd", sizeBytes = 4, createdAt = 3, originalFileName = "receipt.png",
                    linkedEntryId = 1, linkedImportId = null,
                ),
                content = "data".toByteArray(),
            ),
        ),
    )

    @Test
    fun roundTripPreservesData() {
        val passphrase = "correct horse battery staple".toCharArray()
        val encoded = BackupCodec.encode(samplePayload(), passphrase, "1.0", createdAt = 123456789L)
        val decoded = BackupCodec.decode(encoded, "correct horse battery staple".toCharArray())
        assertEquals(BackupCodec.FORMAT_VERSION, decoded.header.formatVersion)
        assertEquals(BackupCodec.CURRENT_SCHEMA_VERSION, decoded.header.databaseSchemaVersion)
        assertEquals("1.0", decoded.header.appVersionName)
        assertEquals(123456789L, decoded.header.createdAt)
        assertEquals(1, decoded.payload.accounts.size)
        assertEquals("Main Bank", decoded.payload.accounts.first().name)
        assertEquals(-25_000L, decoded.payload.ledgerEntries.first().amountPaise)
        assertArrayEquals("data".toByteArray(), decoded.payload.attachments.first().content)
    }

    @Test
    fun wrongPassphraseIsRejected() {
        val encoded = BackupCodec.encode(samplePayload(), "right-pass".toCharArray(), "1.0")
        try {
            BackupCodec.decode(encoded, "wrong-pass".toCharArray())
            fail("Expected failure for wrong passphrase")
        } catch (e: BackupException) {
            assertTrue(e.message.orEmpty().contains("passphrase", ignoreCase = true) || e.message.orEmpty().contains("corrupt", ignoreCase = true))
        }
    }

    @Test
    fun corruptedBackupIsRejected() {
        val encoded = BackupCodec.encode(samplePayload(), "pass".toCharArray(), "1.0")
        val corrupted = encoded.copyOf()
        corrupted[corrupted.size - 5] = (corrupted[corrupted.size - 5].toInt() xor 0xFF).toByte()
        try {
            BackupCodec.decode(corrupted, "pass".toCharArray())
            fail("Expected corruption failure")
        } catch (e: BackupException) {
            assertTrue(e.message.orEmpty().contains("corrupted", ignoreCase = true) || e.message.orEmpty().contains("passphrase", ignoreCase = true))
        }
    }

    @Test
    fun unsupportedSchemaVersionIsRejected() {
        val encoded = BackupCodec.encode(
            samplePayload(),
            "pass".toCharArray(),
            "9.0",
            databaseSchemaVersion = 99,
        )
        try {
            BackupCodec.decode(encoded, "pass".toCharArray())
            fail("Expected schema failure")
        } catch (e: BackupException) {
            assertTrue(e.message.orEmpty().contains("schema", ignoreCase = true))
        }
    }

    @Test
    fun tamperedHeaderIsRejectedByAad() {
        val encoded = BackupCodec.encode(samplePayload(), "pass".toCharArray(), "1.0")
        // Corrupt the app version name byte inside the header; header is AAD-authenticated.
        val header = BackupCodec.inspectHeader(encoded)
        val xml = String(encoded, Charsets.ISO_8859_1)
        val index = xml.indexOf("1.0")
        assertTrue(index > 0)
        val tampered = encoded.copyOf()
        tampered[index + 4] = 0x99.toByte()
        val h = BackupCodec.inspectHeader(encoded)
        assertEquals(header.databaseSchemaVersion, h.databaseSchemaVersion)
        try {
            BackupCodec.decode(tampered, "pass".toCharArray())
            fail("Expected authenticated header failure")
        } catch (e: BackupException) {
            assertTrue(e.message.orEmpty().contains("passphrase", ignoreCase = true) || e.message.orEmpty().contains("corrupt", ignoreCase = true) || e.message.orEmpty().contains("header", ignoreCase = true))
        }
    }
}
