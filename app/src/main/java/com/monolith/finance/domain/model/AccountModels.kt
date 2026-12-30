package com.monolith.finance.domain.model

import com.monolith.finance.core.money.Money

data class Account(
    val id: Long = 0L,
    val name: String,
    val institution: String,
    val type: AccountType,
    val openingBalance: Money,
    val last4: String?,
    val creditLimit: Money?,
    val dueDateEpochDay: Long?,
    val archivedAt: Long?,
    val createdAt: Long,
    val sortOrder: Int = 0,
)

data class AccountSummary(
    val account: Account,
    val balance: Money,
    val instrumentCount: Int,
) {
    val isLiability: Boolean get() = balance.isNegative
    val availableCredit: Money? get() = account.creditLimit?.let { it + balance }
}

data class Category(
    val id: Long = 0L,
    val name: String,
    val kind: CategoryKind,
    val icon: String?,
    val color: String?,
    val archivedAt: Long?,
    val sortOrder: Int = 0,
)

data class PaymentInstrument(
    val id: Long = 0L,
    val name: String,
    val type: InstrumentType,
    val linkedAccountId: Long,
    val last4: String?,
    val network: String?,
    val notes: String?,
    val archivedAt: Long?,
    val createdAt: Long,
)
