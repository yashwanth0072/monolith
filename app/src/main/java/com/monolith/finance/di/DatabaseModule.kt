package com.monolith.finance.di

import android.content.Context
import com.monolith.finance.data.local.MonolithDatabase
import com.monolith.finance.data.local.dao.AccountDao
import com.monolith.finance.data.local.dao.AttachmentDao
import com.monolith.finance.data.local.dao.CategoryDao
import com.monolith.finance.data.local.dao.GoalDao
import com.monolith.finance.data.local.dao.ImportDao
import com.monolith.finance.data.local.dao.InstrumentDao
import com.monolith.finance.data.local.dao.LedgerDao
import com.monolith.finance.data.local.dao.LoanDao
import com.monolith.finance.data.local.dao.SubscriptionDao
import com.monolith.finance.data.local.dao.TransferGroupDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): MonolithDatabase =
        MonolithDatabase.build(context)

    @Provides fun provideAccountDao(db: MonolithDatabase): AccountDao = db.accountDao()
    @Provides fun provideCategoryDao(db: MonolithDatabase): CategoryDao = db.categoryDao()
    @Provides fun provideLedgerDao(db: MonolithDatabase): LedgerDao = db.ledgerDao()
    @Provides fun provideTransferGroupDao(db: MonolithDatabase): TransferGroupDao = db.transferGroupDao()
    @Provides fun provideLoanDao(db: MonolithDatabase): LoanDao = db.loanDao()
    @Provides fun provideGoalDao(db: MonolithDatabase): GoalDao = db.goalDao()
    @Provides fun provideSubscriptionDao(db: MonolithDatabase): SubscriptionDao = db.subscriptionDao()
    @Provides fun provideInstrumentDao(db: MonolithDatabase): InstrumentDao = db.instrumentDao()
    @Provides fun provideAttachmentDao(db: MonolithDatabase): AttachmentDao = db.attachmentDao()
    @Provides fun provideImportDao(db: MonolithDatabase): ImportDao = db.importDao()
}
