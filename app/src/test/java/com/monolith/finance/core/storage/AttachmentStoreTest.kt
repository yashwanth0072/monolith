package com.monolith.finance.core.storage

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.nio.file.Files

class AttachmentStoreTest {
    private lateinit var root: File
    private lateinit var store: AttachmentStore

    @Before
    fun setUp() {
        root = Files.createTempDirectory("monolith-attachments-test").toFile()
        store = AttachmentStore(root)
    }

    @After
    fun tearDown() {
        root.deleteRecursively()
    }

    @Test
    fun storesFileWithHashAndSize() {
        val bytes = "receipt-content".toByteArray()
        val stored = store.save(ByteArrayInputStream(bytes), "PNG")
        assertEquals(bytes.size.toLong(), stored.sizeBytes)
        assertEquals(sha256Hex(bytes), stored.sha256)
        assertTrue(stored.relativePath.startsWith("attachments/"))
        assertTrue(stored.relativePath.endsWith(".png"))
        val readBack = store.readBytes(stored.relativePath)
        assertNotNull(readBack)
        assertTrue(bytes.contentEquals(readBack))
    }

    @Test
    fun failedWriteCleansTemporaryFiles() {
        val failingStream = object : InputStream() {
            private var count = 0
            override fun read(): Int {
                if (count++ == 0) return 65
                throw IOException("disk full")
            }
        }
        var failed = false
        try {
            store.save(failingStream, "pdf")
        } catch (e: IOException) {
            failed = true
        }
        assertTrue(failed)
        val dir = File(root, "attachments")
        assertTrue(dir.listFiles().isNullOrEmpty())
    }

    @Test
    fun emptyFileIsRejected() {
        var failed = false
        try {
            store.save(ByteArrayInputStream(ByteArray(0)), "png")
        } catch (e: IOException) {
            failed = true
        }
        assertTrue(failed)
    }

    @Test
    fun deletionAndOrphanCleanup() {
        val a = store.save(ByteArrayInputStream("one".toByteArray()), "png")
        val b = store.save(ByteArrayInputStream("two".toByteArray()), "jpg")
        assertTrue(store.delete(a.relativePath))
        assertFalse(store.exists(a.relativePath))
        assertNull(store.readBytes(a.relativePath))
        val removed = store.cleanupOrphans(setOf())
        assertEquals(1, removed)
        assertFalse(store.exists(b.relativePath))
    }

    @Test
    fun pathTraversalIsBlocked() {
        var failed = false
        try {
            store.delete("../../secret.txt")
        } catch (_: IOException) {
            failed = true
        }
        assertTrue(failed)
    }
}
