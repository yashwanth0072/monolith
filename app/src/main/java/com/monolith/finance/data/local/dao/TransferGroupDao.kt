package com.monolith.finance.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.monolith.finance.data.local.entity.TransferGroupEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TransferGroupDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(group: TransferGroupEntity)

    @Query("SELECT * FROM transfer_groups WHERE id = :id")
    suspend fun getById(id: String): TransferGroupEntity?

    @Query("SELECT * FROM transfer_groups WHERE id = :id")
    fun observeById(id: String): Flow<TransferGroupEntity?>

    @Query("SELECT * FROM transfer_groups ORDER BY dateEpochDay DESC, createdAt DESC")
    fun observeAll(): Flow<List<TransferGroupEntity>>

    @Query("SELECT * FROM transfer_groups ORDER BY dateEpochDay DESC, createdAt DESC LIMIT :limit")
    suspend fun getRecent(limit: Int): List<TransferGroupEntity>

    @Query("SELECT * FROM transfer_groups ORDER BY id")
    suspend fun getAll(): List<TransferGroupEntity>

    @Query("DELETE FROM transfer_groups WHERE id = :id")
    suspend fun deleteById(id: String)
}
