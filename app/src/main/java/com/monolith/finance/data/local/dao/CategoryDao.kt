package com.monolith.finance.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.monolith.finance.data.local.entity.CategoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CategoryDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(category: CategoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(categories: List<CategoryEntity>)

    @Update
    suspend fun update(category: CategoryEntity)

    @Query("SELECT * FROM categories WHERE id = :id")
    suspend fun getById(id: Long): CategoryEntity?

    @Query("SELECT * FROM categories ORDER BY sortOrder, name")
    fun observeAll(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY id")
    suspend fun getAll(): List<CategoryEntity>

    @Query("SELECT * FROM categories WHERE archivedAt IS NULL ORDER BY sortOrder, name")
    fun observeActive(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories WHERE kind = :kind AND archivedAt IS NULL ORDER BY sortOrder, name")
    suspend fun getByKind(kind: String): List<CategoryEntity>

    @Query("SELECT * FROM categories WHERE name = :name AND kind = :kind LIMIT 1")
    suspend fun findByNameAndKind(name: String, kind: String): CategoryEntity?

    @Query("SELECT COUNT(*) FROM ledger_entries WHERE categoryId = :categoryId")
    suspend fun usageCount(categoryId: Long): Int

    @Query("SELECT COUNT(*) FROM subscriptions WHERE categoryId = :categoryId")
    suspend fun subscriptionUsageCount(categoryId: Long): Int

    @Query("SELECT COUNT(*) FROM goals WHERE categoryId = :categoryId")
    suspend fun goalUsageCount(categoryId: Long): Int

    @Query("SELECT COUNT(*) FROM categories")
    suspend fun count(): Int
}
