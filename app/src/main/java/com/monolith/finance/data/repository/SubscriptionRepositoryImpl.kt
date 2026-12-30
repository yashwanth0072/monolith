package com.monolith.finance.data.repository

import androidx.room.withTransaction
import com.monolith.finance.core.datetime.BillingInterval
import com.monolith.finance.core.datetime.RecurrenceCalculator
import com.monolith.finance.data.local.MonolithDatabase
import com.monolith.finance.data.local.dao.AccountDao
import com.monolith.finance.data.local.dao.CategoryDao
import com.monolith.finance.data.local.dao.GoalDao
import com.monolith.finance.data.local.dao.InstrumentDao
import com.monolith.finance.data.local.dao.LedgerDao
import com.monolith.finance.data.local.dao.SubscriptionDao
import com.monolith.finance.data.local.entity.LedgerEntryEntity
import com.monolith.finance.data.local.entity.SubscriptionEntity
import com.monolith.finance.data.local.entity.SubscriptionOccurrenceEntity
import com.monolith.finance.data.mapper.toDomain
import com.monolith.finance.data.mapper.toEntity
import com.monolith.finance.domain.model.BillingCycle
import com.monolith.finance.domain.model.DomainException
import com.monolith.finance.domain.model.EntryKind
import com.monolith.finance.domain.model.OccurrenceStatus
import com.monolith.finance.domain.model.Subscription
import com.monolith.finance.domain.model.SubscriptionOccurrence
import com.monolith.finance.domain.model.SubscriptionStatus
import com.monolith.finance.domain.model.SubscriptionSummary
import com.monolith.finance.domain.repository.SubscriptionRepository
import com.monolith.finance.domain.usecase.SubscriptionScheduleCalculator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SubscriptionRepositoryImpl @Inject constructor(
    private val database: MonolithDatabase,
    private val subscriptionDao: SubscriptionDao,
    private val categoryDao: CategoryDao,
    private val accountDao: AccountDao,
    private val instrumentDao: InstrumentDao,
    private val ledgerDao: LedgerDao,
    private val goalDao: GoalDao,
) : SubscriptionRepository {

    override fun observeAll(): Flow<List<Subscription>> =
        subscriptionDao.observeAll().map { list -> list.map { it.toDomain() } }

    override fun observeSummaries(): Flow<List<SubscriptionSummary>> {
        val subsAndOccurrences = combine(
            subscriptionDao.observeAll(),
            subscriptionDao.observeAllOccurrences(),
        ) { subs, occurrences -> subs to occurrences }
        return combine(
            subsAndOccurrences,
            categoryDao.observeAll(),
            accountDao.observeAll(),
            instrumentDao.observeAll(),
        ) { (subs, occurrences), categories, accounts, instruments ->
            val domainOccurrences = occurrences.map { it.toDomain() }
            subs.map { entity ->
                val sub = entity.toDomain()
                val occ = domainOccurrences.filter { it.subscriptionId == sub.id }
                val pending = occ.filter { it.status == OccurrenceStatus.PENDING }
                val confirmed = occ.filter { it.status == OccurrenceStatus.CONFIRMED }
                val interval = BillingInterval(sub.intervalUnit, sub.intervalCount)
                val monthly = SubscriptionScheduleCalculator.monthlyEquivalent(sub.amount, interval)
                SubscriptionSummary(
                    subscription = sub,
                    categoryName = categories.firstOrNull { it.id == sub.categoryId }?.name,
                    accountName = accounts.firstOrNull { it.id == sub.accountId }?.name,
                    instrumentName = instruments.firstOrNull { it.id == sub.instrumentId }?.name,
                    monthlyEquivalent = monthly,
                    annualEquivalent = monthly * 12,
                    nextDueEpochDay = pending.minOfOrNull { it.dueDateEpochDay },
                    pendingOccurrences = pending.size,
                    confirmedCount = confirmed.size,
                    totalPaid = com.monolith.finance.core.money.Money(confirmed.sumOf { it.amount.paise }),
                )
            }
        }
    }

    override fun observeSummary(subscriptionId: Long): Flow<SubscriptionSummary?> =
        observeSummaries().map { list -> list.firstOrNull { it.subscription.id == subscriptionId } }

    override fun observeSubscription(subscriptionId: Long): Flow<Subscription?> =
        subscriptionDao.observeById(subscriptionId).map { it?.toDomain() }

    override fun observeOccurrences(subscriptionId: Long): Flow<List<SubscriptionOccurrence>> =
        subscriptionDao.observeOccurrences(subscriptionId).map { list -> list.map { it.toDomain() } }

    override fun observeAllOccurrences(): Flow<List<SubscriptionOccurrence>> =
        subscriptionDao.observeAllOccurrences().map { list -> list.map { it.toDomain() } }

    override suspend fun getSubscription(subscriptionId: Long): Subscription? =
        subscriptionDao.getById(subscriptionId)?.toDomain()

    override suspend fun getOccurrence(occurrenceId: Long): SubscriptionOccurrence? =
        subscriptionDao.getOccurrenceById(occurrenceId)?.toDomain()

    override suspend fun ensureOccurrences() {
        database.withTransaction {
            val today = LocalDate.now()
            val to = today.plusMonths(12)
            val windowStart = today.minusDays(31)
            subscriptionDao.getAll().forEach { entity ->
                if (entity.archivedAt == null && entity.status == SubscriptionStatus.ACTIVE.name) {
                    generateOccurrencesFor(entity, today, windowStart, to)
                }
            }
        }
    }

    private suspend fun generateOccurrencesFor(
        entity: SubscriptionEntity,
        today: LocalDate,
        windowStart: LocalDate,
        windowEnd: LocalDate,
    ) {
        val anchor = LocalDate.ofEpochDay(entity.startDateEpochDay)
        val interval = BillingInterval(
            enumValueOrDefault(entity.intervalUnit, com.monolith.finance.core.datetime.IntervalUnit.MONTH),
            entity.intervalCount.coerceAtLeast(1),
        )
        val start = maxOf(anchor, windowStart)
        val dates = if (anchor.isAfter(windowEnd)) {
            listOf(anchor)
        } else {
            val inRange = RecurrenceCalculator.occurrencesBetween(anchor, interval, start, windowEnd)
            if (inRange.isEmpty()) {
                listOf(RecurrenceCalculator.nextOccurrenceOnOrAfter(anchor, interval, maxOf(today, anchor)))
            } else {
                inRange
            }
        }
        val now = System.currentTimeMillis()
        dates.forEach { date ->
            subscriptionDao.insertOccurrence(
                SubscriptionOccurrenceEntity(
                    subscriptionId = entity.id,
                    dueDateEpochDay = date.toEpochDay(),
                    amountPaise = entity.amountPaise,
                    status = OccurrenceStatus.PENDING.name,
                    confirmedEntryId = null,
                    confirmedAt = null,
                    createdAt = now,
                ),
            )
        }
    }

    private suspend fun validateSubscription(sub: Subscription): Subscription {
        if (sub.name.isBlank()) throw DomainException("Subscription name is required")
        if (!sub.amount.isPositive) throw DomainException("Subscription amount must be greater than zero")
        val interval = SubscriptionScheduleCalculator.canonicalInterval(
            cycle = sub.billingCycle,
            customUnit = sub.intervalUnit,
            customCount = sub.intervalCount,
        )
        val category = categoryDao.getById(sub.categoryId) ?: throw DomainException("Category not found")
        if (category.kind != "EXPENSE") throw DomainException("Subscriptions require an expense category")
        if (category.archivedAt != null) throw DomainException("Category is archived")
        sub.accountId?.let { accountId ->
            val account = accountDao.getById(accountId) ?: throw DomainException("Payment account not found")
            if (account.archivedAt != null) throw DomainException("Payment account is archived")
        }
        sub.instrumentId?.let { instrumentId ->
            val instrument = instrumentDao.getById(instrumentId) ?: throw DomainException("Payment instrument not found")
            if (instrument.archivedAt != null) throw DomainException("Payment instrument is archived")
        }
        return sub.copy(
            name = sub.name.trim(),
            provider = sub.provider?.trim()?.takeIf { it.isNotEmpty() },
            intervalUnit = interval.unit,
            intervalCount = interval.count,
            reminderDaysBefore = sub.reminderDaysBefore.coerceIn(0, 30),
            notes = sub.notes?.trim()?.takeIf { it.isNotEmpty() },
        )
    }

    override suspend fun createSubscription(subscription: Subscription): Long {
        val normalized = validateSubscription(subscription)
        return database.withTransaction {
            val now = System.currentTimeMillis()
            val entityToInsert = normalized.toEntity().copy(
                id = 0L,
                createdAt = now,
                archivedAt = null,
            )
            val id = subscriptionDao.insert(entityToInsert)
            val inserted = entityToInsert.copy(id = id)
            if (inserted.status == SubscriptionStatus.ACTIVE.name) {
                val today = LocalDate.now()
                generateOccurrencesFor(inserted, today, today.minusDays(31), today.plusMonths(12))
            }
            id
        }
    }

    override suspend fun updateSubscription(subscription: Subscription) {
        val normalized = validateSubscription(subscription)
        database.withTransaction {
            val existing = subscriptionDao.getById(subscription.id) ?: throw DomainException("Subscription not found")
            val updated = normalized.toEntity().copy(
                createdAt = existing.createdAt,
                archivedAt = existing.archivedAt,
                status = existing.status,
            )
            subscriptionDao.update(updated)
            subscriptionDao.deletePendingOccurrences(updated.id)
            if (updated.archivedAt == null && updated.status == SubscriptionStatus.ACTIVE.name) {
                val today = LocalDate.now()
                generateOccurrencesFor(updated, today, today.minusDays(31), today.plusMonths(12))
            }
        }
    }

    override suspend fun setStatus(subscriptionId: Long, status: SubscriptionStatus) {
        database.withTransaction {
            val existing = subscriptionDao.getById(subscriptionId) ?: throw DomainException("Subscription not found")
            subscriptionDao.update(existing.copy(status = status.name))
            if (status == SubscriptionStatus.ACTIVE) {
                val today = LocalDate.now()
                generateOccurrencesFor(existing.copy(status = status.name), today, today.minusDays(31), today.plusMonths(12))
            } else if (status == SubscriptionStatus.CANCELLED) {
                subscriptionDao.deletePendingOccurrences(subscriptionId)
            }
        }
    }

    override suspend fun archiveSubscription(subscriptionId: Long) {
        val existing = subscriptionDao.getById(subscriptionId) ?: throw DomainException("Subscription not found")
        subscriptionDao.update(existing.copy(archivedAt = System.currentTimeMillis()))
    }

    override suspend fun deleteSubscription(subscriptionId: Long) {
        database.withTransaction {
            subscriptionDao.getById(subscriptionId) ?: throw DomainException("Subscription not found")
            if (subscriptionDao.confirmedCount(subscriptionId) > 0) {
                throw DomainException("Archive or cancel this subscription; confirmed payment history must be preserved")
            }
            subscriptionDao.deletePendingOccurrences(subscriptionId)
            subscriptionDao.deleteById(subscriptionId)
        }
    }

    override suspend fun confirmOccurrence(
        occurrenceId: Long,
        accountId: Long,
        instrumentId: Long?,
        dateEpochDay: Long,
        note: String?,
    ): Long {
        return database.withTransaction {
            val occurrence = subscriptionDao.getOccurrenceById(occurrenceId)
                ?: throw DomainException("Subscription occurrence not found")
            if (occurrence.status != OccurrenceStatus.PENDING.name) {
                throw DomainException("This occurrence has already been handled")
            }
            val subscription = subscriptionDao.getById(occurrence.subscriptionId)
                ?: throw DomainException("Subscription not found")
            if (subscription.archivedAt != null) throw DomainException("Archived subscriptions cannot be confirmed")
            val account = accountDao.getById(accountId) ?: throw DomainException("Payment account not found")
            if (account.archivedAt != null) throw DomainException("Payment account is archived")
            val category = categoryDao.getById(subscription.categoryId) ?: throw DomainException("Category not found")
            if (category.kind != "EXPENSE") throw DomainException("Subscription category must be an expense category")
            if (occurrence.amountPaise <= 0L) throw DomainException("Invalid occurrence amount")
            val balance = accountDao.balancePaise(accountId) ?: throw DomainException("Payment account not found")
            val earmarked = goalDao.totalEarmarkedForAccountPaise(accountId)
            if (balance - occurrence.amountPaise < earmarked) {
                throw DomainException("Insufficient unallocated balance to confirm this payment")
            }
            val now = System.currentTimeMillis()
            val entryId = ledgerDao.insert(
                LedgerEntryEntity(
                    accountId = accountId,
                    kind = EntryKind.EXPENSE.name,
                    amountPaise = -occurrence.amountPaise,
                    dateEpochDay = dateEpochDay,
                    createdAt = now,
                    categoryId = subscription.categoryId,
                    groupId = null,
                    loanId = null,
                    refundOfEntryId = null,
                    instrumentId = instrumentId ?: subscription.instrumentId,
                    importId = null,
                    description = subscription.name,
                    note = note?.trim()?.takeIf { it.isNotEmpty() } ?: "Subscription payment",
                ),
            )
            subscriptionDao.updateOccurrence(
                occurrence.copy(
                    status = OccurrenceStatus.CONFIRMED.name,
                    confirmedEntryId = entryId,
                    confirmedAt = now,
                ),
            )
            entryId
        }
    }

    override suspend fun skipOccurrence(occurrenceId: Long) {
        val occurrence = subscriptionDao.getOccurrenceById(occurrenceId)
            ?: throw DomainException("Subscription occurrence not found")
        if (occurrence.status != OccurrenceStatus.PENDING.name) {
            throw DomainException("This occurrence has already been handled")
        }
        subscriptionDao.updateOccurrence(occurrence.copy(status = OccurrenceStatus.SKIPPED.name))
    }

    private inline fun <reified T : Enum<T>> enumValueOrDefault(value: String, default: T): T =
        enumValues<T>().firstOrNull { it.name == value } ?: default
}
