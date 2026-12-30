package com.monolith.finance.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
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
import com.monolith.finance.data.local.entity.AccountEntity
import com.monolith.finance.data.local.entity.AttachmentEntity
import com.monolith.finance.data.local.entity.CategoryEntity
import com.monolith.finance.data.local.entity.GoalEntity
import com.monolith.finance.data.local.entity.GoalFundingEntryEntity
import com.monolith.finance.data.local.entity.GoalTrackingEntryEntity
import com.monolith.finance.data.local.entity.ImportRecordEntity
import com.monolith.finance.data.local.entity.LedgerEntryEntity
import com.monolith.finance.data.local.entity.LoanEntity
import com.monolith.finance.data.local.entity.PaymentInstrumentEntity
import com.monolith.finance.data.local.entity.SubscriptionEntity
import com.monolith.finance.data.local.entity.SubscriptionOccurrenceEntity
import com.monolith.finance.data.local.entity.TransferGroupEntity

@Database(
    entities = [
        AccountEntity::class,
        CategoryEntity::class,
        PaymentInstrumentEntity::class,
        LedgerEntryEntity::class,
        TransferGroupEntity::class,
        LoanEntity::class,
        GoalEntity::class,
        GoalTrackingEntryEntity::class,
        GoalFundingEntryEntity::class,
        SubscriptionEntity::class,
        SubscriptionOccurrenceEntity::class,
        AttachmentEntity::class,
        ImportRecordEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class MonolithDatabase : RoomDatabase() {
    abstract fun accountDao(): AccountDao
    abstract fun categoryDao(): CategoryDao
    abstract fun ledgerDao(): LedgerDao
    abstract fun transferGroupDao(): TransferGroupDao
    abstract fun loanDao(): LoanDao
    abstract fun goalDao(): GoalDao
    abstract fun subscriptionDao(): SubscriptionDao
    abstract fun instrumentDao(): InstrumentDao
    abstract fun attachmentDao(): AttachmentDao
    abstract fun importDao(): ImportDao

    companion object {
        const val DATABASE_NAME = "monolith.db"
        const val CURRENT_SCHEMA_VERSION = 1

        fun build(context: Context): MonolithDatabase =
            Room.databaseBuilder(context, MonolithDatabase::class.java, DATABASE_NAME)
                .addCallback(SeedCallback)
                .build()
    }
}

private object SeedCallback : RoomDatabase.Callback() {
    override fun onCreate(db: SupportSQLiteDatabase) {
        super.onCreate(db)
        val expenseCategories = listOf(
            "Dining", "Groceries", "Transport", "Housing & Utilities", "Shopping",
            "Personal care", "Wellness", "Entertainment", "Health", "Education",
            "Subscriptions", "Bills", "Other",
        )
        val incomeCategories = listOf("Salary", "Freelance", "Business", "Interest", "Gift", "Other income")
        var order = 0
        expenseCategories.forEach { name ->
            db.execSQL(
                "INSERT INTO categories (name, kind, icon, color, archivedAt, sortOrder) VALUES (?, 'EXPENSE', NULL, NULL, NULL, ?)",
                arrayOf(name, order++),
            )
        }
        incomeCategories.forEach { name ->
            db.execSQL(
                "INSERT INTO categories (name, kind, icon, color, archivedAt, sortOrder) VALUES (?, 'INCOME', NULL, NULL, NULL, ?)",
                arrayOf(name, order++),
            )
        }
    }
}
