package com.monolith.finance.data.repository

import android.content.Context
import android.net.Uri
import com.monolith.finance.core.storage.AttachmentStore
import com.monolith.finance.data.local.dao.AttachmentDao
import com.monolith.finance.data.local.dao.ImportDao
import com.monolith.finance.data.local.dao.LedgerDao
import com.monolith.finance.data.local.entity.AttachmentEntity
import com.monolith.finance.data.mapper.toDomain
import com.monolith.finance.domain.model.Attachment
import com.monolith.finance.domain.model.DomainException
import com.monolith.finance.domain.repository.AttachmentRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AttachmentRepositoryImpl @Inject constructor(
    private val attachmentDao: AttachmentDao,
    private val ledgerDao: LedgerDao,
    private val importDao: ImportDao,
    private val store: AttachmentStore,
    @ApplicationContext private val context: Context,
) : AttachmentRepository {
    override fun observeAll(): Flow<List<Attachment>> =
        attachmentDao.observeAll().map { list -> list.map { it.toDomain() } }

    override fun observeByEntry(entryId: Long): Flow<List<Attachment>> =
        attachmentDao.observeByEntry(entryId).map { list -> list.map { it.toDomain() } }

    override fun observeByImport(importId: Long): Flow<List<Attachment>> =
        attachmentDao.observeByImport(importId).map { list -> list.map { it.toDomain() } }

    override suspend fun getById(id: Long): Attachment? = attachmentDao.getById(id)?.toDomain()

    override suspend fun saveFromUri(
        uri: Uri,
        originalFileName: String?,
        mimeType: String?,
        linkedEntryId: Long?,
        linkedImportId: Long?,
    ): Long {
        if (linkedEntryId != null && linkedImportId != null) {
            throw DomainException("An attachment can be linked to a transaction or an import, not both")
        }
        if (linkedEntryId != null && ledgerDao.getById(linkedEntryId) == null) {
            throw DomainException("Linked transaction not found")
        }
        if (linkedImportId != null && importDao.getById(linkedImportId) == null) {
            throw DomainException("Linked import record not found")
        }
        val resolver = context.contentResolver
        val resolvedMime = mimeType?.takeIf { it.isNotBlank() }
            ?: resolver.getType(uri)
            ?: "application/octet-stream"
        val extension = originalFileName?.substringAfterLast('.', "")?.takeIf { it.isNotBlank() }
            ?: extensionForMime(resolvedMime)
        val stored = withContext(Dispatchers.IO) {
            val stream = resolver.openInputStream(uri) ?: throw DomainException("Unable to open the selected file")
            try {
                store.save(stream, extension)
            } catch (e: IOException) {
                throw DomainException(e.message ?: "Unable to save attachment")
            }
        }
        return try {
            attachmentDao.insert(
                AttachmentEntity(
                    localFilePath = stored.relativePath,
                    mimeType = resolvedMime,
                    sha256 = stored.sha256,
                    sizeBytes = stored.sizeBytes,
                    createdAt = System.currentTimeMillis(),
                    originalFileName = originalFileName?.takeIf { it.isNotBlank() },
                    linkedEntryId = linkedEntryId,
                    linkedImportId = linkedImportId,
                ),
            )
        } catch (e: Exception) {
            store.delete(stored.relativePath)
            throw e
        }
    }

    override suspend fun delete(id: Long) {
        val existing = attachmentDao.getById(id) ?: throw DomainException("Attachment not found")
        val deleted = withContext(Dispatchers.IO) { store.delete(existing.localFilePath) }
        if (!deleted) throw DomainException("Unable to delete attachment file")
        attachmentDao.deleteById(id)
    }

    override suspend fun cleanupOrphans() {
        val referenced = attachmentDao.getAll().map { it.localFilePath }.toSet()
        withContext(Dispatchers.IO) { store.cleanupOrphans(referenced) }
    }

    private fun extensionForMime(mime: String): String = when (mime.lowercase()) {
        "image/jpeg" -> "jpg"
        "image/png" -> "png"
        "image/webp" -> "webp"
        "image/heic" -> "heic"
        "application/pdf" -> "pdf"
        "text/csv" -> "csv"
        "text/plain" -> "txt"
        else -> "bin"
    }
}
