package com.monolith.finance.di

import com.monolith.finance.data.repository.AccountRepositoryImpl
import com.monolith.finance.data.repository.AttachmentRepositoryImpl
import com.monolith.finance.data.repository.BackupRepositoryImpl
import com.monolith.finance.data.repository.CategoryRepositoryImpl
import com.monolith.finance.data.repository.GoalRepositoryImpl
import com.monolith.finance.data.repository.ImportRepositoryImpl
import com.monolith.finance.data.repository.InstrumentRepositoryImpl
import com.monolith.finance.data.repository.LoanRepositoryImpl
import com.monolith.finance.data.repository.SettingsRepositoryImpl
import com.monolith.finance.data.repository.SubscriptionRepositoryImpl
import com.monolith.finance.data.repository.TransactionRepositoryImpl
import com.monolith.finance.domain.repository.AccountRepository
import com.monolith.finance.domain.repository.AttachmentRepository
import com.monolith.finance.domain.repository.BackupRepository
import com.monolith.finance.domain.repository.CategoryRepository
import com.monolith.finance.domain.repository.GoalRepository
import com.monolith.finance.domain.repository.ImportRepository
import com.monolith.finance.domain.repository.InstrumentRepository
import com.monolith.finance.domain.repository.LoanRepository
import com.monolith.finance.domain.repository.SettingsRepository
import com.monolith.finance.domain.repository.SubscriptionRepository
import com.monolith.finance.domain.repository.TransactionRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds @Singleton abstract fun bindAccountRepository(impl: AccountRepositoryImpl): AccountRepository
    @Binds @Singleton abstract fun bindCategoryRepository(impl: CategoryRepositoryImpl): CategoryRepository
    @Binds @Singleton abstract fun bindTransactionRepository(impl: TransactionRepositoryImpl): TransactionRepository
    @Binds @Singleton abstract fun bindGoalRepository(impl: GoalRepositoryImpl): GoalRepository
    @Binds @Singleton abstract fun bindLoanRepository(impl: LoanRepositoryImpl): LoanRepository
    @Binds @Singleton abstract fun bindSubscriptionRepository(impl: SubscriptionRepositoryImpl): SubscriptionRepository
    @Binds @Singleton abstract fun bindInstrumentRepository(impl: InstrumentRepositoryImpl): InstrumentRepository
    @Binds @Singleton abstract fun bindAttachmentRepository(impl: AttachmentRepositoryImpl): AttachmentRepository
    @Binds @Singleton abstract fun bindImportRepository(impl: ImportRepositoryImpl): ImportRepository
    @Binds @Singleton abstract fun bindBackupRepository(impl: BackupRepositoryImpl): BackupRepository
    @Binds @Singleton abstract fun bindSettingsRepository(impl: SettingsRepositoryImpl): SettingsRepository
}
