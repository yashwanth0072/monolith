package com.monolith.finance.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.monolith.finance.data.local.entity.SubscriptionEntity
import com.monolith.finance.data.local.entity.SubscriptionOccurrenceEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SubscriptionDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(subscription: SubscriptionEntity): Long

    @Update
    suspend fun update(subscription: SubscriptionEntity)

    @Query("DELETE FROM subscriptions WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT * FROM subscriptions WHERE id = :id")
    suspend fun getById(id: Long): SubscriptionEntity?

    @Query("SELECT * FROM subscriptions WHERE id = :id")
    fun observeById(id: Long): Flow<SubscriptionEntity?>

    @Query("SELECT * FROM subscriptions ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<SubscriptionEntity>>

    @Query("SELECT * FROM subscriptions ORDER BY createdAt DESC")
    suspend fun getAll(): List<SubscriptionEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertOccurrence(occurrence: SubscriptionOccurrenceEntity): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertOccurrenceStrict(occurrence: SubscriptionOccurrenceEntity): Long

    @Update
    suspend fun updateOccurrence(occurrence: SubscriptionOccurrenceEntity)

    @Query("SELECT * FROM subscription_occurrences WHERE id = :id")
    suspend fun getOccurrenceById(id: Long): SubscriptionOccurrenceEntity?

    @Query("SELECT * FROM subscription_occurrences WHERE subscriptionId = :subscriptionId ORDER BY dueDateEpochDay")
    suspend fun getOccurrences(subscriptionId: Long): List<SubscriptionOccurrenceEntity>

    @Query("SELECT * FROM subscription_occurrences WHERE subscriptionId = :subscriptionId ORDER BY dueDateEpochDay")
    fun observeOccurrences(subscriptionId: Long): Flow<List<SubscriptionOccurrenceEntity>>

    @Query("SELECT * FROM subscription_occurrences ORDER BY dueDateEpochDay")
    fun observeAllOccurrences(): Flow<List<SubscriptionOccurrenceEntity>>

    @Query("SELECT * FROM subscription_occurrences ORDER BY dueDateEpochDay")
    suspend fun getAllOccurrences(): List<SubscriptionOccurrenceEntity>

    @Query("SELECT * FROM subscription_occurrences WHERE subscriptionId = :subscriptionId AND dueDateEpochDay = :dueDate LIMIT 1")
    suspend fun getOccurrenceByDueDate(subscriptionId: Long, dueDate: Long): SubscriptionOccurrenceEntity?

    @Query("SELECT COUNT(*) FROM subscription_occurrences WHERE subscriptionId = :subscriptionId AND status = 'CONFIRMED'")
    suspend fun confirmedCount(subscriptionId: Long): Int

    @Query("SELECT /* count confirmed occurrences linked to an entry */ COUNT(*) FROM subscription_occurrences WHERE confirmedEntryId = :entryId")
    suspend fun countByConfirmedEntry(entryId: Long): Int

    @Query("SELECT COUNT(*) FROM subscriptions WHERE instrumentId = :instrumentId")
    suspend fun countByInstrument(instrumentId: Long): Int

    @Query("SELECT COUNT(*) FROM subscription_occurrences WHERE subscriptionId = :subscriptionId")
    suspend fun occurrenceCount(subscriptionId: Long): Int

    @Query("SELECT COALESCE(SUM(amountPaise), 0) FROM subscription_occurrences WHERE subscriptionId = :subscriptionId AND status = 'CONFIRMED'")
    suspend fun confirmedTotalPaise(subscriptionId: Long): Long

    @Query("DELETE FROM subscription_occurrences WHERE subscriptionId = :subscriptionId AND status != 'CONFIRMED'")
    suspend fun deletePendingOccurrences(subscriptionId: Long)

    @Query("DELETE FROM subscription_occurrences WHERE subscriptionId = :subscriptionId AND status = 'PENDING' AND dueDateEpochDay > :afterEpochDay")
    suspend fun deleteFuturePendingOccurrences(subscriptionId: Long, afterEpochDay: Long)
}
