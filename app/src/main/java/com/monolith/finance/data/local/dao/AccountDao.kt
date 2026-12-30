package com.monolith.finance.data.local.dao

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.monolith.finance.data.local.entity.AccountEntity
import kotlinx.coroutines.flow.Flow

data class AccountSummaryRow(
    @Embedded val account: AccountEntity,
    val balancePaise: Long,
    val instrumentCount: Int,
)

@Dao
interface AccountDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(account: AccountEntity): Long

    @Update
    suspend fun update(account: AccountEntity)

    @Query("DELETE FROM accounts WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT * FROM accounts WHERE id = :id")
    suspend fun getById(id: Long): AccountEntity?

    @Query("SELECT * FROM accounts WHERE id = :id")
    fun observeById(id: Long): Flow<AccountEntity?>

    @Query("SELECT * FROM accounts ORDER BY sortOrder, id")
    fun observeAll(): Flow<List<AccountEntity>>

    @Query("SELECT * FROM accounts ORDER BY id")
    suspend fun getAll(): List<AccountEntity>

    @Query("SELECT * FROM accounts WHERE archivedAt IS NULL ORDER BY sortOrder, id")
    fun observeActive(): Flow<List<AccountEntity>>

    @Query(
        """
        SELECT a.*,
            (a.openingBalancePaise + COALESCE((SELECT SUM(l.amountPaise) FROM ledger_entries l WHERE l.accountId = a.id), 0)) AS balancePaise,
            (SELECT COUNT(*) FROM payment_instruments i WHERE i.linkedAccountId = a.id AND i.archivedAt IS NULL) AS instrumentCount
        FROM accounts a
        ORDER BY a.sortOrder, a.id
        """
    )
    fun observeSummaries(): Flow<List<AccountSummaryRow>>

    @Query(
        """
        SELECT a.*,
            (a.openingBalancePaise + COALESCE((SELECT SUM(l.amountPaise) FROM ledger_entries l WHERE l.accountId = a.id), 0)) AS balancePaise,
            (SELECT COUNT(*) FROM payment_instruments i WHERE i.linkedAccountId = a.id AND i.archivedAt IS NULL) AS instrumentCount
        FROM accounts a
        WHERE a.id = :accountId
        """
    )
    fun observeSummary(accountId: Long): Flow<AccountSummaryRow?>

    @Query(
        """
        SELECT openingBalancePaise + COALESCE((SELECT SUM(amountPaise) FROM ledger_entries WHERE accountId = :accountId), 0)
        FROM accounts WHERE id = :accountId
        """
    )
    suspend fun balancePaise(accountId: Long): Long?

    @Query("SELECT COUNT(*) FROM ledger_entries WHERE accountId = :accountId")
    suspend fun ledgerCount(accountId: Long): Int

    @Query("SELECT COUNT(*) FROM payment_instruments WHERE linkedAccountId = :accountId")
    suspend fun instrumentCount(accountId: Long): Int

    @Query("SELECT COUNT(*) FROM goals WHERE linkedAccountId = :accountId")
    suspend fun linkedGoalCount(accountId: Long): Int

    @Query("SELECT COUNT(*) FROM import_records WHERE accountId = :accountId")
    suspend fun importCount(accountId: Long): Int

    @Query("SELECT COUNT(*) FROM subscriptions WHERE accountId = :accountId")
    suspend fun subscriptionCount(accountId: Long): Int
}
