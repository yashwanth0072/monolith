package com.monolith.finance.data.repository

import com.monolith.finance.data.local.dao.InstrumentDao
import com.monolith.finance.data.local.dao.LedgerDao
import com.monolith.finance.data.local.dao.SubscriptionDao
import com.monolith.finance.data.local.entity.PaymentInstrumentEntity
import com.monolith.finance.data.mapper.toDomain
import com.monolith.finance.data.mapper.toEntity
import com.monolith.finance.domain.model.DomainException
import com.monolith.finance.domain.model.InstrumentType
import com.monolith.finance.domain.model.PaymentInstrument
import com.monolith.finance.domain.repository.InstrumentRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class InstrumentRepositoryImpl @Inject constructor(
    private val instrumentDao: InstrumentDao,
    private val ledgerDao: LedgerDao,
    private val subscriptionDao: SubscriptionDao,
) : InstrumentRepository {
    override fun observeAll(): Flow<List<PaymentInstrument>> =
        instrumentDao.observeAll().map { list -> list.map { it.toDomain() } }

    override fun observeActive(): Flow<List<PaymentInstrument>> =
        instrumentDao.observeActive().map { list -> list.map { it.toDomain() } }

    override fun observeByAccount(accountId: Long): Flow<List<PaymentInstrument>> =
        instrumentDao.observeByAccount(accountId).map { list -> list.map { it.toDomain() } }

    override suspend fun getById(id: Long): PaymentInstrument? = instrumentDao.getById(id)?.toDomain()

    override suspend fun create(
        name: String,
        type: InstrumentType,
        linkedAccountId: Long,
        last4: String?,
        network: String?,
        notes: String?,
    ): Long {
        val clean = name.trim()
        if (clean.isEmpty()) throw DomainException("Instrument label is required")
        val entity = PaymentInstrument(
            name = clean,
            type = type,
            linkedAccountId = linkedAccountId,
            last4 = last4?.trim()?.takeIf { it.isNotEmpty() },
            network = network?.trim()?.takeIf { it.isNotEmpty() },
            notes = notes?.trim()?.takeIf { it.isNotEmpty() },
            archivedAt = null,
            createdAt = System.currentTimeMillis(),
        ).toEntity()
        return instrumentDao.insert(entity)
    }

    override suspend fun update(instrument: PaymentInstrument) {
        val clean = instrument.name.trim()
        if (clean.isEmpty()) throw DomainException("Instrument label is required")
        val existing = instrumentDao.getById(instrument.id) ?: throw DomainException("Payment instrument not found")
        instrumentDao.update(
            existing.copy(
                name = clean,
                type = instrument.type.name,
                linkedAccountId = instrument.linkedAccountId,
                last4 = instrument.last4?.trim()?.takeIf { it.isNotEmpty() },
                network = instrument.network?.trim()?.takeIf { it.isNotEmpty() },
                notes = instrument.notes?.trim()?.takeIf { it.isNotEmpty() },
            ),
        )
    }

    override suspend fun archive(id: Long) {
        val existing = instrumentDao.getById(id) ?: throw DomainException("Payment instrument not found")
        instrumentDao.update(existing.copy(archivedAt = System.currentTimeMillis()))
    }

    override suspend fun delete(id: Long) {
        instrumentDao.getById(id) ?: throw DomainException("Payment instrument not found")
        if (ledgerDao.entryCountByInstrument(id) > 0) {
            throw DomainException("This instrument is referenced by transactions. Archive it instead.")
        }
        if (subscriptionDao.countByInstrument(id) > 0) {
            throw DomainException("This instrument is referenced by subscriptions. Archive it instead.")
        }
        instrumentDao.deleteById(id)
    }
}
