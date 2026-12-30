package com.monolith.finance.domain.model

enum class AccountType(val label: String) {
    BANK("Bank account"),
    CASH("Physical cash"),
    WALLET("Digital wallet"),
    SAVINGS("Savings"),
    CREDIT_CARD("Credit card"),
    OTHER("Other"),
}

enum class CategoryKind(val label: String) {
    INCOME("Income"),
    EXPENSE("Expense"),
}

enum class EntryKind(val label: String) {
    INCOME("Income"),
    EXPENSE("Expense"),
    REFUND("Refund"),
    ADJUSTMENT("Adjustment"),
    TRANSFER_OUT("Transfer out"),
    TRANSFER_IN("Transfer in"),
    LOAN_DISBURSEMENT("Loan disbursement"),
    LOAN_REPAYMENT_PRINCIPAL("Loan principal"),
    LOAN_REPAYMENT_INTEREST("Loan interest");

    val isTransfer: Boolean get() = this == TRANSFER_OUT || this == TRANSFER_IN
    val isLoan: Boolean get() = this == LOAN_DISBURSEMENT || this == LOAN_REPAYMENT_PRINCIPAL || this == LOAN_REPAYMENT_INTEREST
    val isExpenseLike: Boolean get() = this == EXPENSE || this == REFUND
    val isIncomeLike: Boolean get() = this == INCOME
    val isEditableSimple: Boolean get() = this == INCOME || this == EXPENSE || this == ADJUSTMENT
}

enum class GoalType(val label: String) {
    SAVINGS("Savings"),
    SPENDING("Spending"),
    ALLOCATION("Allocation"),
}

enum class GoalStatus { ACTIVE, ARCHIVED }

enum class LoanDirection(val label: String) {
    LENT("Money lent"),
    BORROWED("Money borrowed"),
}

enum class LoanStatus(val label: String) {
    ACTIVE("Active"),
    CLOSED("Settled"),
    ARCHIVED("Archived"),
}

enum class SubscriptionStatus(val label: String) {
    ACTIVE("Active"),
    PAUSED("Paused"),
    CANCELLED("Cancelled"),
}

enum class BillingCycle(val label: String) {
    WEEKLY("Weekly"),
    MONTHLY("Monthly"),
    QUARTERLY("Quarterly"),
    HALF_YEARLY("Half-yearly"),
    YEARLY("Yearly"),
    CUSTOM("Custom"),
}

enum class OccurrenceStatus { PENDING, CONFIRMED, SKIPPED }

enum class InstrumentType(val label: String) {
    UPI("UPI handle"),
    DEBIT_CARD("Debit card"),
    CREDIT_CARD("Credit card"),
    BANK_ACCOUNT("Bank account"),
    WALLET("Wallet"),
    CASH("Cash"),
}

enum class ImportStatus(val label: String) {
    COMPLETED("Imported"),
    REVERSED("Reversed"),
    FAILED("Failed"),
}

enum class TransactionTypeOption(val label: String) {
    EXPENSE("Expense"),
    INCOME("Income"),
    TRANSFER("Transfer"),
    REFUND("Refund"),
    ADJUSTMENT("Adjustment"),
    LOAN_LEND("Lend"),
    LOAN_BORROW("Borrow"),
}
