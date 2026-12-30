package com.monolith.finance.core.navigation

object Routes {
    const val HOME = "home"
    const val GOALS = "goals"
    const val REPORTS = "reports"
    const val MORE = "more"

    const val ADD = "add"
    const val ADD_PATTERN = "add?editId={editId}"
    fun add(editId: Long? = null): String = if (editId == null) ADD else "add?editId=$editId"

    const val TRANSACTIONS = "transactions"
    const val TRANSACTION_DETAIL = "transaction/{entryId}"
    fun transactionDetail(entryId: Long): String = "transaction/$entryId"

    const val GOAL_DETAIL = "goal/{goalId}"
    fun goalDetail(goalId: Long): String = "goal/$goalId"

    const val ACCOUNTS = "accounts"
    const val ACCOUNT_DETAIL = "account/{accountId}"
    fun accountDetail(accountId: Long): String = "account/$accountId"

    const val INSTRUMENTS = "instruments"

    const val SUBSCRIPTIONS = "subscriptions"
    const val SUBSCRIPTION_DETAIL = "subscription/{subscriptionId}"
    fun subscriptionDetail(subscriptionId: Long): String = "subscription/$subscriptionId"

    const val LOANS = "loans"
    const val LOAN_DETAIL = "loan/{loanId}"
    fun loanDetail(loanId: Long): String = "loan/$loanId"

    const val REPORT_DETAIL = "report/{year}/{month}"
    fun reportDetail(year: Int, month: Int): String = "report/$year/$month"

    const val IMPORTS = "imports"
    const val ATTACHMENTS = "attachments"
    const val SETTINGS = "settings"
    const val BACKUP = "backup"
}
