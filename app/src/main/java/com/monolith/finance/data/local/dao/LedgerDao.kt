package com.monolith.finance.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.monolith.finance.data.local.entity.LedgerEntryDetailRow
import com.monolith.finance.data.local.entity.LedgerEntryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface LedgerDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entry: LedgerEntryEntity): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(entries: List<LedgerEntryEntity>): List<Long>

    @Update
    suspend fun update(entry: LedgerEntryEntity)

    @Query("DELETE FROM ledger_entries WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT * FROM ledger_entries WHERE id = :id")
    suspend fun getById(id: Long): LedgerEntryEntity?

    @Query("SELECT * FROM ledger_entries WHERE id = :id")
    fun observeById(id: Long): Flow<LedgerEntryEntity?>

    @Query("SELECT * FROM ledger_entries ORDER BY dateEpochDay DESC, createdAt DESC, id DESC")
    fun observeAll(): Flow<List<LedgerEntryEntity>>

    @Query("SELECT * FROM ledger_entries ORDER BY id")
    suspend fun getAll(): List<LedgerEntryEntity>

    @Query("SELECT * FROM ledger_entries WHERE groupId = :groupId ORDER BY id")
    suspend fun getByGroupId(groupId: String): List<LedgerEntryEntity>

    @Query("SELECT * FROM ledger_entries WHERE groupId = :groupId ORDER BY id")
    fun observeByGroupId(groupId: String): Flow<List<LedgerEntryEntity>>

    @Query("SELECT * FROM ledger_entries WHERE loanId = :loanId ORDER BY dateEpochDay DESC, id DESC")
    suspend fun getByLoanId(loanId: Long): List<LedgerEntryEntity>

    @Query("SELECT * FROM ledger_entries WHERE loanId = :loanId ORDER BY dateEpochDay DESC, id DESC")
    fun observeByLoanId(loanId: Long): Flow<List<LedgerEntryEntity>>

    @Query("SELECT * FROM ledger_entries WHERE importId = :importId ORDER BY id")
    suspend fun getByImportId(importId: Long): List<LedgerEntryEntity>

    @Query("SELECT * FROM ledger_entries WHERE importId = :importId ORDER BY id")
    fun observeByImportId(importId: Long): Flow<List<LedgerEntryEntity>>

    @Query("SELECT * FROM ledger_entries WHERE dateEpochDay BETWEEN :fromEpochDay AND :toEpochDay ORDER BY dateEpochDay DESC, id DESC")
    suspend fun getInRange(fromEpochDay: Long, toEpochDay: Long): List<LedgerEntryEntity>

    @Query("SELECT * FROM ledger_entries WHERE accountId = :accountId AND dateEpochDay BETWEEN :fromEpochDay AND :toEpochDay ORDER BY dateEpochDay DESC, id DESC")
    suspend fun getForAccountInRange(accountId: Long, fromEpochDay: Long, toEpochDay: Long): List<LedgerEntryEntity>

    @Query("SELECT COALESCE(SUM(amountPaise), 0) FROM ledger_entries WHERE kind = 'REFUND' AND refundOfEntryId = :expenseId")
    suspend fun refundedPaise(expenseId: Long): Long

    @Query("SELECT COUNT(*) FROM ledger_entries WHERE refundOfEntryId = :entryId")
    suspend fun dependentCount(entryId: Long): Int

    @Query("SELECT COUNT(*) FROM ledger_entries WHERE categoryId = :categoryId")
    suspend fun entryCountByCategory(categoryId: Long): Int

    @Query("SELECT COUNT(*) FROM ledger_entries WHERE instrumentId = :instrumentId")
    suspend fun entryCountByInstrument(instrumentId: Long): Int

    @Query("DELETE FROM ledger_entries WHERE importId = :importId")
    suspend fun deleteByImportId(importId: Long)

    @Query(
        """
        SELECT l.*, a.name AS accountName, a.institution AS accountInstitution, a.last4 AS accountLast4,
            a.type AS accountType, c.name AS categoryName, i.name AS instrumentName
        FROM ledger_entries l
        INNER JOIN accounts a ON a.id = l.accountId
        LEFT JOIN categories c ON c.id = l.categoryId
        LEFT JOIN payment_instruments i ON i.id = l.instrumentId
        ORDER BY l.dateEpochDay DESC, l.createdAt DESC, l.id DESC
        """
    )
    fun observeAllDetailed(): Flow<List<LedgerEntryDetailRow>>

    @Query(
        """
        SELECT l.*, a.name AS accountName, a.institution AS accountInstitution, a.last4 AS accountLast4,
            a.type AS accountType, c.name AS categoryName, i.name AS instrumentName
        FROM ledger_entries l
        INNER JOIN accounts a ON a.id = l.accountId
        LEFT JOIN categories c ON c.id = l.categoryId
        LEFT JOIN payment_instruments i ON i.id = l.instrumentId
        WHERE l.accountId = :accountId
        ORDER BY l.dateEpochDay DESC, l.createdAt DESC, l.id DESC
        """
    )
    fun observeByAccountDetailed(accountId: Long): Flow<List<LedgerEntryDetailRow>>

    @Query(
        """
        SELECT l.*, a.name AS accountName, a.institution AS accountInstitution, a.last4 AS accountLast4,
            a.type AS accountType, c.name AS categoryName, i.name AS instrumentName
        FROM ledger_entries l
        INNER JOIN accounts a ON a.id = l.accountId
        LEFT JOIN categories c ON c.id = l.categoryId
        LEFT JOIN payment_instruments i ON i.id = l.instrumentId
        WHERE l.id = :entryId
        """
    )
    fun observeDetailById(entryId: Long): Flow<LedgerEntryDetailRow?>
}
