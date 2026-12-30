package com.monolith.finance.data.repository

import androidx.room.withTransaction
import com.monolith.finance.data.local.MonolithDatabase
import com.monolith.finance.data.local.dao.CategoryDao
import com.monolith.finance.data.local.dao.GoalDao
import com.monolith.finance.data.local.dao.LedgerDao
import com.monolith.finance.data.local.dao.SubscriptionDao
import com.monolith.finance.data.local.entity.CategoryEntity
import com.monolith.finance.data.mapper.toDomain
import com.monolith.finance.data.mapper.toEntity
import com.monolith.finance.domain.model.Category
import com.monolith.finance.domain.model.CategoryKind
import com.monolith.finance.domain.model.DomainException
import com.monolith.finance.domain.repository.CategoryRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CategoryRepositoryImpl @Inject constructor(
    private val categoryDao: CategoryDao,
    private val ledgerDao: LedgerDao,
    private val subscriptionDao: SubscriptionDao,
    private val goalDao: GoalDao,
    private val database: MonolithDatabase,
) : CategoryRepository {
    override fun observeAll(): Flow<List<Category>> = categoryDao.observeAll().map { list -> list.map { it.toDomain() } }

    override fun observeActive(): Flow<List<Category>> = categoryDao.observeActive().map { list -> list.map { it.toDomain() } }

    override suspend fun getById(categoryId: Long): Category? = categoryDao.getById(categoryId)?.toDomain()

    override suspend fun create(name: String, kind: CategoryKind): Long {
        val clean = name.trim()
        if (clean.isEmpty()) throw DomainException("Category name is required")
        if (categoryDao.findByNameAndKind(clean, kind.name) != null) {
            throw DomainException("A category with this name already exists")
        }
        return categoryDao.insert(
            CategoryEntity(
                name = clean,
                kind = kind.name,
                icon = null,
                color = null,
                archivedAt = null,
                sortOrder = 100,
            ),
        )
    }

    override suspend fun update(category: Category) {
        val clean = category.name.trim()
        if (clean.isEmpty()) throw DomainException("Category name is required")
        categoryDao.update(category.copy(name = clean).toEntity())
    }

    override suspend fun archive(categoryId: Long) {
        val existing = categoryDao.getById(categoryId) ?: throw DomainException("Category not found")
        categoryDao.update(existing.copy(archivedAt = System.currentTimeMillis()))
    }

    override suspend fun delete(categoryId: Long) {
        database.withTransaction {
            categoryDao.getById(categoryId) ?: throw DomainException("Category not found")
            val obstacles = mutableListOf<String>()
            if (ledgerDao.entryCountByCategory(categoryId) > 0) obstacles.add("transactions")
            if (categoryDao.subscriptionUsageCount(categoryId) > 0) obstacles.add("subscriptions")
            if (goalDao.getGoals().any { it.categoryId == categoryId }) obstacles.add("goals")
            if (obstacles.isNotEmpty()) {
                throw DomainException("Cannot delete this category; it is referenced by ${obstacles.joinToString(", ")}. Archive it instead.")
            }
            categoryDao.update(categoryDao.getById(categoryId)!!.copy(archivedAt = System.currentTimeMillis()))
        }
    }
}
