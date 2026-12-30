package com.monolith.finance.core.storage

import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest
import java.util.UUID

class AttachmentStore(private val filesDir: File) {
    data class StoredFile(
        val relativePath: String,
        val sha256: String,
        val sizeBytes: Long,
    )

    private val attachmentsDir: File get() = File(filesDir, ATTACHMENTS_DIR)

    fun ensureDirectory() {
        if (!attachmentsDir.exists() && !attachmentsDir.mkdirs()) {
            throw IOException("Unable to create attachments directory")
        }
    }

    /**
     * Safe write: stream to temp file while hashing, verify non-empty, then atomically rename.
     * Metadata should only be inserted after this returns successfully.
     */
    fun save(input: InputStream, preferredExtension: String? = null): StoredFile {
        ensureDirectory()
        val extension = sanitizeExtension(preferredExtension)
        val token = UUID.randomUUID().toString()
        val temp = File(attachmentsDir, ".tmp-$token")
        val finalName = if (extension.isEmpty()) token else "$token.$extension"
        val finalFile = File(attachmentsDir, finalName)
        val digest = MessageDigest.getInstance("SHA-256")
        var size = 0L
        try {
            FileOutputStream(temp).use { output ->
                val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    output.write(buffer, 0, read)
                    digest.update(buffer, 0, read)
                    size += read
                }
                output.flush()
            }
            if (size <= 0L) throw IOException("Attachment file is empty")
            if (!temp.renameTo(finalFile)) {
                throw IOException("Unable to move attachment into place")
            }
            val hash = digest.digest().joinToString("") { "%02x".format(it) }
            return StoredFile(
                relativePath = "$ATTACHMENTS_DIR/$finalName",
                sha256 = hash,
                sizeBytes = size,
            )
        } catch (e: Exception) {
            if (temp.exists()) temp.delete()
            if (finalFile.exists()) finalFile.delete()
            throw if (e is IOException) e else IOException("Attachment write failed", e)
        } finally {
            try {
                input.close()
            } catch (_: Exception) {
            }
        }
    }

    fun fileFor(relativePath: String): File {
        val resolved = File(filesDir, relativePath).canonicalFile
        val root = filesDir.canonicalFile
        if (!resolved.path.startsWith(root.path + File.separator)) {
            throw IOException("Invalid attachment path")
        }
        return resolved
    }

    fun exists(relativePath: String): Boolean = try {
        fileFor(relativePath).exists()
    } catch (_: IOException) {
        false
    }

    fun readBytes(relativePath: String): ByteArray? = try {
        val file = fileFor(relativePath)
        if (!file.exists()) null else FileInputStream(file).use { it.readBytes() }
    } catch (_: IOException) {
        null
    }

    fun writeBytesForBackup(relativePath: String, bytes: ByteArray): Boolean = try {
        val file = fileFor(relativePath)
        file.parentFile?.mkdirs()
        FileOutputStream(file).use { it.write(bytes) }
        true
    } catch (_: IOException) {
        false
    }

    /** Deletes the file. Returns true only if the file was removed (or did not exist). */
    fun delete(relativePath: String): Boolean {
        val file = fileFor(relativePath)
        return !file.exists() || file.delete()
    }

    /** Removes files in the attachments directory that are not referenced by metadata. */
    fun cleanupOrphans(referencedRelativePaths: Set<String>): Int {
        if (!attachmentsDir.exists()) return 0
        var removed = 0
        val files = attachmentsDir.listFiles()?.toList().orEmpty()
        files.forEach { file ->
            if (file.isFile) {
                val relative = "$ATTACHMENTS_DIR/${file.name}"
                if (file.name.startsWith(".tmp-")) {
                    if (file.delete()) removed++
                } else if (relative !in referencedRelativePaths) {
                    if (file.delete()) removed++
                }
            }
        }
        return removed
    }

    fun listRelativePaths(): List<String> {
        if (!attachmentsDir.exists()) return emptyList()
        return attachmentsDir.listFiles()?.filter { it.isFile && !it.name.startsWith(".tmp-") }
            ?.map { "$ATTACHMENTS_DIR/${it.name}" }
            .orEmpty()
    }

    private fun sanitizeExtension(raw: String?): String {
        val value = raw?.trim()?.lowercase()?.removePrefix(".") ?: return ""
        val filtered = value.filter { it.isLetterOrDigit() }
        return filtered.take(8)
    }

    companion object {
        const val ATTACHMENTS_DIR = "attachments"
    }
}
