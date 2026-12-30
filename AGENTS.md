# Monolith — Engineering Guide

Monolith is an offline-first, local-first personal finance Android application for personal use.
Package: `com.monolith.finance`. Currency: INR (₹). No backend, no authentication, no network dependency.

The Google Stitch export under `design-reference/` is a **visual reference only**. Nothing in the
app loads, embeds or depends on Stitch HTML or images at runtime; the app continues to build and
run if that directory is deleted. Cover imagery and Manrope are bundled as Android resources.

## 1. Build & toolchain

- Gradle wrapper: 9.6.0
- Android Gradle Plugin: 9.5.3 — **AGP 9 built-in Kotlin** is used.
  - Do **not** add the legacy `org.jetbrains.kotlin.android` plugin.
  - Do **not** add `org.jetbrains.kotlin.kapt`; annotation processing is KSP only.
- Kotlin / Compose compiler plugin: 2.2.10
- KSP: **2.3.16** (standalone KSP2 versioning).
  - `2.2.10-2.0.2` was tried and failed under AGP 9 built-in Kotlin ("Using kotlin.sourceSets DSL…
    not allowed"). KSP 2.3.16 works with the existing AGP 9.5.3 toolchain; no Gradle property hacks
    were used. `android.disallowKotlinSourceSets` was **not** changed.
- Hilt: 2.61 (KSP compiler, Hilt Gradle plugin) — validated by `HiltSmokeTest`.
- Room: 2.8.5 (KSP compiler, schema export to `app/schemas/`).
- Compose BOM: 2026.02.01; Material 3 + material-icons-extended.
- Navigation Compose: 2.10.2; Lifecycle 2.11.1; Activity Compose 1.13.1; Core KTX 1.20.0.
- WorkManager: 2.12.0 + `androidx.hilt:hilt-work` 1.4.0; DataStore 1.3.0; Coroutines 1.11.0.
- minSdk 26, compileSdk/targetSdk 37, Java target 11.
- Tests: JUnit 4.13.2, Robolectric 4.18.1 (SDK 36 pin), androidx.test core 1.7.0,
  coroutines-test 1.11.0. `forkEvery = 1` isolates each test class JVM: Robolectric registers a
  Conscrypt provider that otherwise breaks JVM JCE jar verification on JDK 25 for the backup crypto
  test.

Commands:

```powershell
.\gradlew.bat assembleDebug
.\gradlew.bat testDebugUnitTest
.\gradlew.bat lintDebug
.\gradlew.bat installDebug   # requires a connected emulator/device
```

## 2. Architecture

Single `:app` module, MVVM + Repository + domain use cases, feature-oriented packages.

```
com.monolith.finance
├── MonolithApplication.kt        (@HiltAndroidApp, WorkManager Configuration.Provider)
├── MainActivity.kt               (@AndroidEntryPoint, edge-to-edge, global hide-balances state)
├── AppShellViewModel.kt          (settings StateFlow, startup occurrence + orphan maintenance)
├── di/                           (AppModule, DatabaseModule, RepositoryModule; SmokeModule)
├── core/
│   ├── common/                   (MonolithViewModel/launchAction, ActionStatus)
│   ├── money/                    (Money, MoneyFormatter, InterestMath, PercentMath, SubscriptionScheduleCalculator)
│   ├── datetime/                 (RecurrenceCalculator, BillingInterval)
│   ├── backup/                   (BackupCodec, BackupPayload/Header, BackupException)
│   ├── storage/                  (AttachmentStore, sha256Hex)
│   ├── designsystem/             (Color, Type, Theme, Components)
│   ├── navigation/               (Routes, MonolithNavHost, MonolithBottomBar)
│   └── util/                     (DateUtils, UriUtils)
├── domain/
│   ├── model/                    (domain models + enums + DomainException)
│   ├── repository/               (repository interfaces)
│   └── usecase/                  (ReportingCalculator, CsvImportParser, ...)
├── data/
│   ├── local/                    (MonolithDatabase, entities, DAOs, SeedCallback)
│   ├── mapper/                   (entity ↔ domain)
│   └── repository/               (implementations; all financial invariants enforced here)
├── feature/
│   ├── home/ accounts/ transactions/ goals/ subscriptions/ loans/
│   ├── reports/ imports/ attachments/ instruments/ backup/ settings/ more/
└── work/                         (SubscriptionWorker)
```

Conventions:

- Screens are Composables that observe immutable `StateFlow` UI state from `@HiltViewModel`s.
- No database access or business logic in Composables; ViewModels call repositories/use cases.
- ViewModels extend `MonolithViewModel`; operations run through `launchAction` so `DomainException`
  messages surface as `ActionStatus.Error` instead of crashing.
- Repositories own invariant enforcement and use `database.withTransaction` for multi-row writes.
- Entities are never exposed to the UI; domain models are mapped in `data/mapper/Mappers.kt`.
- `LocalHideBalances` masks every monetary amount via `AmountText`.

## 3. Design system

Tokens live in `core/designsystem` (never scatter hardcoded colours):

| Token | Value |
|---|---|
| Background | `#0D0E10` |
| Surface | `#151619` |
| Elevated surface | `#1D1F23` |
| Floating surface | `#292B30` |
| Primary text | `#F4F4F5` |
| Secondary text | `#A1A1AA` |
| Muted text | `#686B73` |
| Outline / Outline variant | `#2E3036` / `#222429` |
| Income / Expense / Warning / Error | `#7CC4A0` / `#D98A82` / `#D9B978` / `#E07A7A` |

Typography is Manrope (`res/font/manrope.ttf`) with the editorial scale (hero 32sp, headline
28sp, headline-md 22sp, title 16sp, body 14/13sp, label 12/11sp, tight negative tracking,
tabular numerals on amounts). Spacing uses 4/8/12/16/20/24/32 with 20dp page margins; shapes
use 24dp editorial cards, 16dp controls, pill buttons (999dp). Hierarchy is tonal stepping + 1px
hairlines, not drop shadows. Shared components: `MonolithCard`, `MonolithTopBar`, `PrimaryButton`,
`SecondaryButton`, `RoundIconButton`, `MonolithTextField`, `MonolithDropdown`, `MonolithDateField`,
`AmountText`, `ProgressBar`, `SectionHeader`, `InfoRow`, `EmptyState`, `ErrorBanner`,
`ConfirmDialog`, `TransactionRow`, `IconActionRow`, `SmallTag`.

The five bottom-navigation destinations are exactly **Home, Goals, Add, Reports, More**.
Add is the central primary action opening the transaction editor. Subscriptions, loans, accounts,
imports, attachments and backup are secondary destinations reachable from Home/More.

## 4. Financial invariants (non-negotiable)

### Money
- `Money` is `@JvmInline value class Money(val paise: Long)` in `core/money/Money.kt`.
- **Never use `Float`/`Double` for monetary calculations** (including tests). Interest uses
  `BigInteger` half-up rounding (`InterestMath`); display percentages use `PercentMath`
  (integer/BigInteger). Parsing uses string arithmetic with no floating point.
- `MoneyFormatter` formats Indian grouping (`₹1,23,456.78`) and trims `.00` by default.

### Ledger (`ledger_entries`)
Single source of truth for balances. Account balance is always derived:
`openingBalancePaise + SUM(ledger_entries.amountPaise WHERE accountId = account.id)`.
No mutable/stored account balance exists.

Signed amount convention (positive increases account balance, negative decreases):

| Kind | Sign | Notes |
|---|---|---|
| `INCOME` | + | Category must match INCOME; counts as income |
| `EXPENSE` | − | Category must match EXPENSE; net spending base |
| `REFUND` | + | Must link `refundOfEntryId` to an EXPENSE; category inherited via original; cumulative refunds capped at original magnitude |
| `ADJUSTMENT` | ± | Explicit reconciliation correction with required audit note; excluded from income/expense/loan/goal spending reports |
| `TRANSFER_OUT` | − | Source leg of paired transfer; shares `groupId` with IN matching group |
| `TRANSFER_IN` | + | Destination leg; paired atomically |
| `LOAN_DISBURSEMENT` | + for BORROWED, − for LENT | Requires `loanId`; never ordinary income/expense |
| `LOAN_REPAYMENT_PRINCIPAL` | − for BORROWED, + for LENT | Reduces loan outstanding only |
| `LOAN_REPAYMENT_INTEREST` | − for BORROWED, + for LENT | Never reduces principal; reported separately under loans |

Unique index `(groupId, kind)` prevents duplicate legs in a group. Transfers write group + both
legs (+ optional goal funding entry) in one Room transaction; deleting a transfer deletes both legs
or is blocked when goal funding or attachments reference it.

### Net spending & refunds
Applied consistently to reports, summaries, SpendingGoal and history:

`netSpending(scope) = SUM(−amount_paise for EXPENSE in scope) − SUM(amount_paise for REFUND whose original expense is in scope)`

Refunds are attributed to the **original expense's date window and category**, regardless of the
refund date; refunds affect the account on their **actual date** (cash-flow distinction).
`ReportingCalculator.cashFlow` keeps actual-date inflows/outflows separate from cohort net spending.
Refunds cannot exceed the original expense (transactional check; tested partial/full/multiple).

### Goals — three types, no Budget
There is **no Budget entity, table, DAO, screen or package**. Goals are `SAVINGS`, `SPENDING`,
`ALLOCATION` (status only ACTIVE/ARCHIVED; achievement is derived).

- **Tracking entries** (`goal_tracking_entries`): informational deltas for tracked savings and
  allocation goals. Never touch account balances. Rejected for SPENDING and linked SAVINGS goals.
- **Goal funding ledger** (`goal_funding_entries`): linked savings goals only. Every row references
  a real `TRANSFER_IN`/`TRANSFER_OUT` ledger leg (`ledgerEntryId` UNIQUE), its transfer group and
  account; `deltaPaise` equals the leg amount (+ funding, − release). Funding/release only happens
  through `TransactionRepository.recordTransfer(..., goalId)`. Linked savings progress =
  `SUM(goal_funding_entries.deltaPaise)` — **never the whole linked account balance**.
- **Earmark invariant**: `totalEarmarked(account) <= derived account balance`. Any operation that
  lowers balance (expense, untagged transfer out, loan outflow, negative adjustment, refund
  reversal, subscription confirmation, import) checks post-balance ≥ total earmarks. Tagged
  releases lower balance and earmark together. Unique `ledgerEntryId` prevents one transfer leg
  being attributed to multiple goals.
- **SpendingGoal**: progress = `netSpending` for its start/end window (open-ended if no end) and
  optional expense category. No manual contributions.
- **AllocationGoal**: `SUM(goal_tracking_entries.deltaPaise)`; intention only, never fabricates
  movement.
- Actual transfers and contribution/tracking history are separate models.

### Subscriptions
- `subscriptions` stores billing cycle (WEEKLY, MONTHLY, QUARTERLY, HALF_YEARLY, YEARLY, CUSTOM)
  plus normalized `intervalUnit` (DAY/WEEK/MONTH/YEAR) and `intervalCount >= 1`.
  Standard presets normalize to canonical intervals (1 WEEK; 1/3/6/12 MONTH).
- Dates are computed from the original anchor with `RecurrenceCalculator.occurrenceDate`
  (never iteratively), using `java.time.LocalDate`: DAY/WEEK add calendar days/weeks; MONTH/YEAR
  add months and clamp to the last day of the target month (Jan 31 → Feb 28/29 → Mar 31; yearly
  from Feb 29 → Feb 28 non-leap, Feb 29 leap). No drift.
- `subscription_occurrences` has UNIQUE `(subscriptionId, dueDateEpochDay)` and UNIQUE nullable
  `confirmedEntryId`. Occurrence generation is idempotent (`INSERT OR IGNORE`).
- Scheduled occurrences are **not** ledger entries/expenses. Confirming a PENDING occurrence in one
  transaction creates exactly one EXPENSE (snapshot amount, subscription category, chosen account)
  and marks it CONFIRMED; repeat confirmation fails; SKIPPED can never be confirmed. Deleting a
  subscription with confirmed history is blocked; archive/cancel instead.
- `SubscriptionWorker` (HiltWorker + HiltWorkerFactory, default WorkManager initializer removed in
  manifest) runs daily to ensure occurrences.

### Loans
- `loans` stores person, direction (BORROWED/LENT), principal, optional annual rate in bps,
  start/due dates, status ACTIVE/CLOSED, notes, archive timestamp.
- Disbursement and repayments write the loan ledger kinds above. Outstanding principal =
  disbursed principal − principal repayments (abs sums); interest never reduces principal.
  Over-repayment is rejected; loan closes when outstanding reaches 0. Loan kinds are excluded from
  ordinary income, spending, SpendingGoal progress and cash-flow summaries.
- Edit changes person/due/rate/notes only; amounts/direction are immutable. Delete is blocked when
  any loan ledger entry exists.

### Accounts & payment instruments
- Account types: BANK, CASH, WALLET, SAVINGS, CREDIT_CARD, OTHER. Credit cards store a credit limit
  and due date; balances are signed (negative = liability), `availableCredit = limit + balance`.
- Payment instruments (`payment_instruments`) are metadata linked to exactly one account; they
  have **no balance**. Ledger entries post to an account and optionally reference an instrument for
  display. Multiple instruments on one account cannot double-count balances.
- Adjust balance creates an explicit signed ADJUSTMENT entry with an audit note (for credit cards
  the UI takes outstanding and converts to negative balance). Editing opening balance is guarded
  by the earmark invariant.

### Attachments
- Metadata includes relative app-private path (`attachments/<uuid>.<ext>` under `filesDir`),
  MIME, SHA-256, size, timestamp, optional linked entry **or** import record (mutually exclusive).
- Safe write: temp file → stream SHA-256/size → reject empty → rename → insert metadata; failures
  clean temp/final files. Files use ContentResolver/SAF picker (no broad storage permission);
  opening uses FileProvider (`${applicationId}.fileprovider`). Deleting removes file + row;
  `cleanupOrphans` sweeps `.tmp-*` and unreferenced files. Parent deletion is blocked while
  attachments reference the entry. Archiving/editing parents keeps attachments.

### Imports
- V1 CSV workflow: content read via SAF, UTF-8, ≤15 MB. Required date/description/amount columns
  (or debit/credit columns); optional type/category. Supported dates: ISO, dd/MM/yyyy, dd-MM-yyyy,
  yyyy/MM/dd, d/M/yyyy. Signed amounts: negative = expense, positive = income unless type says
  otherwise; debit/credit columns force expense/income.
- Preview parses rows, validates amounts/dates, flags errors and duplicates (fingerprint of target
  account + date + kind + amount + lowercased description, against existing ledger AND within the
  file). Import writes ImportRecord + valid ledger entries in one transaction; any failure
  (e.g. overdraft/earmarked funds) rolls back completely. Reversal removes imported entries only
  when no refunds/attachments reference them, checks earmark availability, keeps the ImportRecord
  marked REVERSED.

### Database lifecycle & schema
- All Room FKs between financial records use `NO_ACTION` (never CASCADE) so records never disappear
  silently. Ledger `groupId` intentionally has no FK to `transfer_groups` because loan repayment
  principal/interest legs share a group id too; `(groupId, kind)` is unique and transfers are
  validated/inserted transactionally.
- Archive (`archivedAt` / status) is the default lifecycle: accounts, goals, loans, subscriptions,
  instruments, categories. Archived accounts remain in history; active pickers exclude them.
- Permanent deletion requires explicit confirmation and is blocked when dependents exist:
  accounts with ledger/instruments/goals/imports/subscriptions; entries with refunds, goal funding,
  confirmed subscription occurrence or attachments; transfer groups with goal funding/attachments;
  goals with tracking/funding history; loans with ledger; subscriptions with confirmed occurrences;
  instruments/categories in use. Ledger entries amounts/accounts/dates are not edited in place for
  transfers/loans/refunds; single income/expense/adjustment edits go through `updateSimpleEntry`
  with balance/earmark/refund-cap revalidation.
- Room database version 1, schema JSON exported to `app/schemas/com.monolith.finance.data.local.MonolithDatabase/1.json`.
  `Room.databaseBuilder` does **not** use destructive fallback. Future schema changes must bump
  `@Database(version)` and add explicit `Migration` objects to the builder, and update backup
  schema support/tests. Seed categories are inserted via `SeedCallback.onCreate` only.

## 5. Backup & Recovery

- Envelope: `[4-byte headerLen][header bytes][ciphertext]`. Header (UTF-8 length-prefixed):
  magic `MONOLITH_BACKUP`, `formatVersion` (1), `databaseSchemaVersion` (currently 1), app version
  name, `createdAt`, PBKDF2 iteration count (120,000), 16-byte random salt, 12-byte random IV.
- Key derivation: PBKDF2WithHmacSHA256 → 256-bit key; cipher AES-256-GCM (128-bit tag). The entire
  header is passed as AAD, so any header tampering fails authentication. Keys are wiped after use.
  The passphrase is user-controlled and portable — no device-bound Keystore key is required to
  decrypt. (JDK test environments use SunJCE when present; Android uses platform default.)
- Payload binary-serialized tables: accounts, categories, payment instruments, loans, goals,
  goal tracking, transfer groups, subscriptions, subscription occurrences, ledger entries, goal
  funding, import records, and attachment metadata + file bytes.
- Local snapshots: `context.noBackupFilesDir/backups/backup-<timestamp>.mtb` (never auto-backed).
  Can be exported to user-chosen files via SAF (CreateDocument) and imported from arbitrary files.
- Restore: decode + authenticate + schema check → validate every FK/reference in memory → write
  attachment files → `database.withTransaction` with `PRAGMA defer_foreign_keys=ON` to clear and
  reinsert everything in order → orphan sweep. Wrong passphrase, corrupt bytes, unsupported
  schema/format and invalid references throw `DomainException` before touching the live DB;
  a transaction failure rolls back and deletes staged attachment writes, preserving existing data.
  `BackupCodecTest` + `FinanceRepositoryTest` cover roundtrip, wrong passphrase, corruption, header
  tamper, unsupported schema, invalid references and restored attachment bytes.
- Android Auto Backup/device transfer (`backup_rules.xml`, `data_extraction_rules.xml`) explicitly
  exclude entire `database` domain (Room DB + WAL/SHM), `file/datastore/`, `file/attachments/` and
  `sharedpref` for both cloud backup and device transfer. The encrypted export is the deliberate
  recovery mechanism.

## 6. Testing

- `core/money/MoneyTest`: paise arithmetic, overflow, Indian grouping, exact string parsing,
  half-up interest (BigInteger).
- `core/money/SubscriptionScheduleCalculatorTest` + `core/datetime/RecurrenceCalculatorTest`:
  weekly/monthly/quarterly/half-yearly/yearly/custom intervals, anchor-based month-end clamping,
  leap years, next occurrence/range.
- `domain/usecase/ReportingCalculatorTest`: partial/full/multiple refunds, refund in later period
  (cohort net spending vs actual-date cash flow), transfers/loans/adjustments excluded, SpendingGoal
  progress, category breakdown.
- `domain/usecase/CsvImportParserTest`: signed amounts, type overrides, debit/credit columns,
  quoted fields, invalid row errors.
- `core/storage/AttachmentStoreTest`: write/hash/size, failed-write cleanup, empty rejection,
  deletion/orphan cleanup, path traversal rejection.
- `core/backup/BackupCodecTest`: roundtrip, wrong passphrase, corruption, unsupported schema,
  AAD header tamper.
- `data/repository/FinanceRepositoryTest` (Robolectric + in-memory Room): transfer atomicity/pairs,
  balance calculations, refund caps/partial/full, tracked/linked/allocation/spending goals,
  funding ledger progress vs unrelated account balance, duplicate attribution unique constraint,
  earmark insufficiency across expense/transfer/adjustment/multiple goals, subscription occurrence
  idempotency + single-expense confirmation + skip + delete guard, custom interval dates, loans
  BORROWED/LENT + principal/interest/outstanding/overpayment/closure/report exclusion, account
  archive/delete guards/adjustment, instrument no-balance/delete guard, CSV import preview/duplicate
  detection/atomic rollback/reversal, backup restore validation + preserved DB on failure + restored
  attachment bytes, transfer group deletion guard.
- `HiltSmokeTest`: KSP + Hilt injection on AGP 9 built-in Kotlin.
- `MonolithNavigationTest` (instrumented Compose test): verifies the five bottom destinations
  and real screen navigation on an API 37 emulator.

Run `.\gradlew.bat assembleDebug testDebugUnitTest lintDebug` and
`.\gradlew.bat connectedDebugAndroidTest` (requires emulator/device).
Device verification was performed on a `Medium_Phone_API_37.0` emulator: instrumented navigation
test passes; app cold-launches; creating an account, adding an expense through the keypad, balance
recalculation and persistence across force-stop/relaunch were exercised manually via ADB/UIAutomator.

## 7. Known limitations / intentionally deferred

- **Smart Capture** (ACTION_SEND share intent + on-device OCR) is intentionally not built; no
  permissions/intent filters were added. Architecture is ready for a later `core/ocr` module.
- Device verification used an API 37 emulator for the navigation test and core account/expense
  flows. Screen-by-screen visual comparison against every Stitch screenshot, deep flows (backup
  export/restore UI, SAF import, attachment picker) and accessibility sweep were not exhaustively
  exercised on-device; they are covered by compilation, unit/Robolectric tests and static checks.
- Reports "Export PDF" is not implemented; Export CSV and Share summary are implemented as native
  share intents (text CSV / text summary) instead. Account activity exports CSV text via share.
- Subscriptions renewal calendar is presented as an upcoming-occurrence list inside subscription
  detail; there is no separate month-grid Calendar screen (and it is not a bottom-nav destination).
- SpendingGoal uses one date window in V1 (recurrence can be added later); no Budget feature exists.
- Settings omits non-functional notification/lock placeholders (only real, persisted controls are
  shown). No app lock/biometric in V1.
- Approval is not recorded in UI as a stored status; it is derived from progress vs target.
- Loan repayment/transfer group IDs share the ledger `groupId` column; unique `(groupId,kind)` plus
  repository validation enforce consistency (see DB lifecycle section).
- Database is not encrypted at rest (app-private storage); encrypted portable backup is provided.
- Attachment backup includes file bytes in the encrypted archive; large attachment libraries will
  increase backup size and memory use during encode/decode.
