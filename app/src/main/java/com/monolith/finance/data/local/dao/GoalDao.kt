package com.monolith.finance.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.monolith.finance.data.local.entity.GoalEntity
import com.monolith.finance.data.local.entity.GoalFundingEntryEntity
import com.monolith.finance.data.local.entity.GoalTrackingEntryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface GoalDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertGoal(goal: GoalEntity): Long

    @Update
    suspend fun updateGoal(goal: GoalEntity)

    @Query("DELETE FROM goals WHERE id = :id")
    suspend fun deleteGoalById(id: Long)

    @Query("SELECT * FROM goals WHERE id = :id")
    suspend fun getGoalById(id: Long): GoalEntity?

    @Query("SELECT * FROM goals WHERE id = :id")
    fun observeGoalById(id: Long): Flow<GoalEntity?>

    @Query("SELECT * FROM goals ORDER BY createdAt DESC")
    fun observeGoals(): Flow<List<GoalEntity>>

    @Query("SELECT * FROM goals ORDER BY createdAt DESC")
    suspend fun getGoals(): List<GoalEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertTracking(entry: GoalTrackingEntryEntity): Long

    @Query("SELECT * FROM goal_tracking_entries WHERE goalId = :goalId ORDER BY dateEpochDay DESC, id DESC")
    suspend fun getTracking(goalId: Long): List<GoalTrackingEntryEntity>

    @Query("SELECT * FROM goal_tracking_entries WHERE goalId = :goalId ORDER BY dateEpochDay DESC, id DESC")
    fun observeTracking(goalId: Long): Flow<List<GoalTrackingEntryEntity>>

    @Query("SELECT * FROM goal_tracking_entries ORDER BY dateEpochDay DESC, id DESC")
    fun observeAllTracking(): Flow<List<GoalTrackingEntryEntity>>

    @Query("SELECT * FROM goal_tracking_entries ORDER BY id")
    suspend fun getAllTracking(): List<GoalTrackingEntryEntity>

    @Query("SELECT COALESCE(SUM(deltaPaise), 0) FROM goal_tracking_entries WHERE goalId = :goalId")
    suspend fun trackingTotalPaise(goalId: Long): Long

    @Query("SELECT COUNT(*) FROM goal_tracking_entries WHERE goalId = :goalId")
    suspend fun trackingCount(goalId: Long): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertFunding(entry: GoalFundingEntryEntity): Long

    @Query("SELECT * FROM goal_funding_entries WHERE goalId = :goalId ORDER BY dateEpochDay DESC, id DESC")
    suspend fun getFunding(goalId: Long): List<GoalFundingEntryEntity>

    @Query("SELECT * FROM goal_funding_entries WHERE goalId = :goalId ORDER BY dateEpochDay DESC, id DESC")
    fun observeFunding(goalId: Long): Flow<List<GoalFundingEntryEntity>>

    @Query("SELECT * FROM goal_funding_entries WHERE ledgerEntryId = :ledgerEntryId")
    suspend fun getFundingByLedgerEntry(ledgerEntryId: Long): GoalFundingEntryEntity?

    @Query("SELECT COALESCE(SUM(deltaPaise), 0) FROM goal_funding_entries WHERE goalId = :goalId")
    suspend fun fundingTotalPaise(goalId: Long): Long

    @Query("SELECT COALESCE(SUM(deltaPaise), 0) FROM goal_funding_entries WHERE accountId = :accountId")
    suspend fun totalEarmarkedForAccountPaise(accountId: Long): Long

    @Query("SELECT COUNT(*) FROM goal_funding_entries WHERE goalId = :goalId")
    suspend fun fundingCount(goalId: Long): Int

    @Query("SELECT * FROM goal_funding_entries ORDER BY dateEpochDay DESC, id DESC")
    fun observeAllFunding(): Flow<List<GoalFundingEntryEntity>>

    @Query("SELECT * FROM goal_funding_entries ORDER BY id")
    suspend fun getAllFunding(): List<GoalFundingEntryEntity>
}
