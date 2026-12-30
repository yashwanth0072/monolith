package com.monolith.finance.data.mapper

import com.monolith.finance.core.datetime.IntervalUnit
import com.monolith.finance.core.money.Money
import com.monolith.finance.data.local.dao.AccountSummaryRow
import com.monolith.finance.data.local.entity.AccountEntity
import com.monolith.finance.data.local.entity.AttachmentEntity
import com.monolith.finance.data.local.entity.CategoryEntity
import com.monolith.finance.data.local.entity.GoalEntity
import com.monolith.finance.data.local.entity.GoalFundingEntryEntity
import com.monolith.finance.data.local.entity.GoalTrackingEntryEntity
import com.monolith.finance.data.local.entity.ImportRecordEntity
import com.monolith.finance.data.local.entity.LedgerEntryDetailRow
import com.monolith.finance.data.local.entity.LedgerEntryEntity
import com.monolith.finance.data.local.entity.LoanEntity
import com.monolith.finance.data.local.entity.PaymentInstrumentEntity
import com.monolith.finance.data.local.entity.SubscriptionEntity
import com.monolith.finance.data.local.entity.SubscriptionOccurrenceEntity
import com.monolith.finance.data.local.entity.TransferGroupEntity
import com.monolith.finance.domain.model.Account
import com.monolith.finance.domain.model.AccountSummary
import com.monolith.finance.domain.model.AccountType
import com.monolith.finance.domain.model.Attachment
import com.monolith.finance.domain.model.BillingCycle
import com.monolith.finance.domain.model.Category
import com.monolith.finance.domain.model.CategoryKind
import com.monolith.finance.domain.model.EntryKind
import com.monolith.finance.domain.model.Goal
import com.monolith.finance.domain.model.GoalFundingEntry
import com.monolith.finance.domain.model.GoalStatus
import com.monolith.finance.domain.model.GoalTrackingEntry
import com.monolith.finance.domain.model.GoalType
import com.monolith.finance.domain.model.ImportRecord
import com.monolith.finance.domain.model.ImportStatus
import com.monolith.finance.domain.model.InstrumentType
import com.monolith.finance.domain.model.LedgerEntry
import com.monolith.finance.domain.model.LedgerEntryDetail
import com.monolith.finance.domain.model.Loan
import com.monolith.finance.domain.model.LoanDirection
import com.monolith.finance.domain.model.LoanStatus
import com.monolith.finance.domain.model.OccurrenceStatus
import com.monolith.finance.domain.model.PaymentInstrument
import com.monolith.finance.domain.model.Subscription
import com.monolith.finance.domain.model.SubscriptionOccurrence
import com.monolith.finance.domain.model.SubscriptionStatus
import com.monolith.finance.domain.model.TransferGroup

fun AccountEntity.toDomain() = Account(
    id = id,
    name = name,
    institution = institution,
    type = enumValueOrDefault(type, AccountType.OTHER),
    openingBalance = Money(openingBalancePaise),
    last4 = last4,
    creditLimit = creditLimitPaise?.let { Money(it) },
    dueDateEpochDay = dueDateEpochDay,
    archivedAt = archivedAt,
    createdAt = createdAt,
    sortOrder = sortOrder,
)

fun AccountSummaryRow.toDomain() = AccountSummary(
    account = account.toDomain(),
    balance = Money(balancePaise),
    instrumentCount = instrumentCount,
)

fun Account.toEntity() = AccountEntity(
    id = id,
    name = name,
    institution = institution,
    type = type.name,
    openingBalancePaise = openingBalance.paise,
    last4 = last4,
    creditLimitPaise = creditLimit?.paise,
    dueDateEpochDay = dueDateEpochDay,
    archivedAt = archivedAt,
    createdAt = createdAt,
    sortOrder = sortOrder,
)

fun CategoryEntity.toDomain() = Category(
    id = id,
    name = name,
    kind = enumValueOrDefault(kind, CategoryKind.EXPENSE),
    icon = icon,
    color = color,
    archivedAt = archivedAt,
    sortOrder = sortOrder,
)

fun Category.toEntity() = CategoryEntity(
    id = id,
    name = name,
    kind = kind.name,
    icon = icon,
    color = color,
    archivedAt = archivedAt,
    sortOrder = sortOrder,
)

fun PaymentInstrumentEntity.toDomain() = PaymentInstrument(
    id = id,
    name = name,
    type = enumValueOrDefault(type, InstrumentType.WALLET),
    linkedAccountId = linkedAccountId,
    last4 = last4,
    network = network,
    notes = notes,
    archivedAt = archivedAt,
    createdAt = createdAt,
)

fun PaymentInstrument.toEntity() = PaymentInstrumentEntity(
    id = id,
    name = name,
    type = type.name,
    linkedAccountId = linkedAccountId,
    last4 = last4,
    network = network,
    notes = notes,
    archivedAt = archivedAt,
    createdAt = createdAt,
)

fun LedgerEntryEntity.toDomain() = LedgerEntry(
    id = id,
    accountId = accountId,
    kind = enumValueOrDefault(kind, EntryKind.EXPENSE),
    amount = Money(amountPaise),
    dateEpochDay = dateEpochDay,
    createdAt = createdAt,
    categoryId = categoryId,
    groupId = groupId,
    loanId = loanId,
    refundOfEntryId = refundOfEntryId,
    instrumentId = instrumentId,
    importId = importId,
    description = description,
    note = note,
)

fun LedgerEntryDetailRow.toDomain() = LedgerEntryDetail(
    entry = entry.toDomain(),
    accountName = accountName,
    accountInstitution = accountInstitution,
    accountLast4 = accountLast4,
    accountType = enumValueOrDefault(accountType, AccountType.OTHER),
    categoryName = categoryName,
    instrumentName = instrumentName,
)

fun TransferGroupEntity.toDomain() = TransferGroup(
    id = id,
    fromAccountId = fromAccountId,
    toAccountId = toAccountId,
    dateEpochDay = dateEpochDay,
    note = note,
    createdAt = createdAt,
)

fun LoanEntity.toDomain() = Loan(
    id = id,
    personName = personName,
    direction = enumValueOrDefault(direction, LoanDirection.BORROWED),
    principal = Money(principalPaise),
    interestRateBps = interestRateBps,
    startDateEpochDay = startDateEpochDay,
    dueDateEpochDay = dueDateEpochDay,
    status = enumValueOrDefault(status, LoanStatus.ACTIVE),
    notes = notes,
    archivedAt = archivedAt,
    createdAt = createdAt,
)

fun Loan.toEntity() = LoanEntity(
    id = id,
    personName = personName,
    direction = direction.name,
    principalPaise = principal.paise,
    interestRateBps = interestRateBps,
    startDateEpochDay = startDateEpochDay,
    dueDateEpochDay = dueDateEpochDay,
    status = status.name,
    notes = notes,
    archivedAt = archivedAt,
    createdAt = createdAt,
)

fun GoalEntity.toDomain() = Goal(
    id = id,
    type = enumValueOrDefault(type, GoalType.SAVINGS),
    name = name,
    target = Money(targetPaise),
    startDateEpochDay = startDateEpochDay,
    endDateEpochDay = endDateEpochDay,
    categoryId = categoryId,
    linkedAccountId = linkedAccountId,
    status = enumValueOrDefault(status, GoalStatus.ACTIVE),
    description = description,
    createdAt = createdAt,
    archivedAt = archivedAt,
)

fun Goal.toEntity() = GoalEntity(
    id = id,
    type = type.name,
    name = name,
    targetPaise = target.paise,
    startDateEpochDay = startDateEpochDay,
    endDateEpochDay = endDateEpochDay,
    categoryId = categoryId,
    linkedAccountId = linkedAccountId,
    status = status.name,
    description = description,
    createdAt = createdAt,
    archivedAt = archivedAt,
)

fun GoalTrackingEntryEntity.toDomain() = GoalTrackingEntry(
    id = id,
    goalId = goalId,
    delta = Money(deltaPaise),
    dateEpochDay = dateEpochDay,
    note = note,
    createdAt = createdAt,
)

fun GoalFundingEntryEntity.toDomain() = GoalFundingEntry(
    id = id,
    goalId = goalId,
    accountId = accountId,
    transferGroupId = transferGroupId,
    ledgerEntryId = ledgerEntryId,
    delta = Money(deltaPaise),
    dateEpochDay = dateEpochDay,
    note = note,
    createdAt = createdAt,
)

fun SubscriptionEntity.toDomain() = Subscription(
    id = id,
    name = name,
    provider = provider,
    amount = Money(amountPaise),
    billingCycle = enumValueOrDefault(billingCycle, BillingCycle.MONTHLY),
    intervalUnit = enumValueOrDefault(intervalUnit, IntervalUnit.MONTH),
    intervalCount = intervalCount,
    startDateEpochDay = startDateEpochDay,
    categoryId = categoryId,
    accountId = accountId,
    instrumentId = instrumentId,
    status = enumValueOrDefault(status, SubscriptionStatus.ACTIVE),
    reminderDaysBefore = reminderDaysBefore,
    autoRenew = autoRenew,
    trialEndDateEpochDay = trialEndDateEpochDay,
    notes = notes,
    createdAt = createdAt,
    archivedAt = archivedAt,
)

fun Subscription.toEntity() = SubscriptionEntity(
    id = id,
    name = name,
    provider = provider,
    amountPaise = amount.paise,
    billingCycle = billingCycle.name,
    intervalUnit = intervalUnit.name,
    intervalCount = intervalCount,
    startDateEpochDay = startDateEpochDay,
    categoryId = categoryId,
    accountId = accountId,
    instrumentId = instrumentId,
    status = status.name,
    reminderDaysBefore = reminderDaysBefore,
    autoRenew = autoRenew,
    trialEndDateEpochDay = trialEndDateEpochDay,
    notes = notes,
    createdAt = createdAt,
    archivedAt = archivedAt,
)

fun SubscriptionOccurrenceEntity.toDomain() = SubscriptionOccurrence(
    id = id,
    subscriptionId = subscriptionId,
    dueDateEpochDay = dueDateEpochDay,
    amount = Money(amountPaise),
    status = enumValueOrDefault(status, OccurrenceStatus.PENDING),
    confirmedEntryId = confirmedEntryId,
    confirmedAt = confirmedAt,
    createdAt = createdAt,
)

fun AttachmentEntity.toDomain() = Attachment(
    id = id,
    localFilePath = localFilePath,
    mimeType = mimeType,
    sha256 = sha256,
    sizeBytes = sizeBytes,
    createdAt = createdAt,
    originalFileName = originalFileName,
    linkedEntryId = linkedEntryId,
    linkedImportId = linkedImportId,
)

fun ImportRecordEntity.toDomain() = ImportRecord(
    id = id,
    fileName = fileName,
    sourceType = sourceType,
    status = enumValueOrDefault(status, ImportStatus.COMPLETED),
    importedAt = importedAt,
    accountId = accountId,
    rowCount = rowCount,
    importedCount = importedCount,
    skippedCount = skippedCount,
    totalIncome = Money(totalIncomePaise),
    totalExpense = Money(totalExpensePaise),
    fileHash = fileHash,
    notes = notes,
)

private inline fun <reified T : Enum<T>> enumValueOrDefault(value: String, default: T): T =
    enumValues<T>().firstOrNull { it.name == value } ?: default
