package com.monolith.finance.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.monolith.finance.data.local.entity.AttachmentEntity
import com.monolith.finance.data.local.entity.ImportRecordEntity
import com.monolith.finance.data.local.entity.PaymentInstrumentEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface InstrumentDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(instrument: PaymentInstrumentEntity): Long

    @Update
    suspend fun update(instrument: PaymentInstrumentEntity)

    @Query("DELETE FROM payment_instruments WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT * FROM payment_instruments WHERE id = :id")
    suspend fun getById(id: Long): PaymentInstrumentEntity?

    @Query("SELECT * FROM payment_instruments ORDER BY archivedAt IS NOT NULL, name")
    fun observeAll(): Flow<List<PaymentInstrumentEntity>>

    @Query("SELECT * FROM payment_instruments WHERE archivedAt IS NULL ORDER BY name")
    fun observeActive(): Flow<List<PaymentInstrumentEntity>>

    @Query("SELECT * FROM payment_instruments WHERE linkedAccountId = :accountId AND archivedAt IS NULL ORDER BY name")
    suspend fun getActiveByAccount(accountId: Long): List<PaymentInstrumentEntity>

    @Query("SELECT * FROM payment_instruments WHERE linkedAccountId = :accountId ORDER BY name")
    fun observeByAccount(accountId: Long): Flow<List<PaymentInstrumentEntity>>

    @Query("SELECT * FROM payment_instruments ORDER BY id")
    suspend fun getAll(): List<PaymentInstrumentEntity>
}

@Dao
interface AttachmentDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(attachment: AttachmentEntity): Long

    @Query("DELETE FROM attachments WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT * FROM attachments WHERE id = :id")
    suspend fun getById(id: Long): AttachmentEntity?

    @Query("SELECT * FROM attachments ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<AttachmentEntity>>

    @Query("SELECT * FROM attachments WHERE linkedEntryId = :entryId ORDER BY createdAt DESC")
    fun observeByEntry(entryId: Long): Flow<List<AttachmentEntity>>

    @Query("SELECT * FROM attachments WHERE linkedImportId = :importId ORDER BY createdAt DESC")
    fun observeByImport(importId: Long): Flow<List<AttachmentEntity>>

    @Query("SELECT * FROM attachments ORDER BY id")
    suspend fun getAll(): List<AttachmentEntity>

    @Query("SELECT COUNT(*) FROM attachments WHERE linkedEntryId = :entryId")
    suspend fun countByEntry(entryId: Long): Int
}

@Dao
interface ImportDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(record: ImportRecordEntity): Long

    @Update
    suspend fun update(record: ImportRecordEntity)

    @Query("DELETE FROM import_records WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT * FROM import_records WHERE id = :id")
    suspend fun getById(id: Long): ImportRecordEntity?

    @Query("SELECT * FROM import_records ORDER BY importedAt DESC")
    fun observeAll(): Flow<List<ImportRecordEntity>>

    @Query("SELECT * FROM import_records ORDER BY importedAt DESC")
    suspend fun getAll(): List<ImportRecordEntity>

    @Query("SELECT COUNT(*) FROM import_records WHERE accountId = :accountId")
    suspend fun countByAccount(accountId: Long): Int
}
