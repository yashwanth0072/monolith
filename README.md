<div align="center">

# MONOLITH

### A clearer view of your money.

An offline-first personal finance app for Android.  
Designed around privacy, clarity, and complete financial control.

<br/>

![Platform](https://img.shields.io/badge/Platform-Android-3DDC84?style=flat-square&logo=android&logoColor=white)
![Language](https://img.shields.io/badge/Language-Kotlin-7F52FF?style=flat-square&logo=kotlin&logoColor=white)
![UI](https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white)
![Storage](https://img.shields.io/badge/Storage-Offline--First-6B7280?style=flat-square)
![License](https://img.shields.io/badge/License-MIT-2563EB?style=flat-square)

<br/>

</div>

---

## Overview

Monolith is a personal finance application built to make managing money simpler and more intentional.

It brings accounts, transactions, financial goals, subscriptions, loans, and reports into one place — without relying on cloud services or requiring an account.

Your financial data stays on your device. The app is designed to work offline, with encrypted backups for portability.

<div align="center">

**Private by design. Simple by nature.**

</div>

---

## At a glance

| | |
|---|---|
| **Platform** | Android |
| **Language** | Kotlin |
| **Interface** | Jetpack Compose |
| **Architecture** | MVVM + Repository |
| **Database** | Room |
| **Preferences** | DataStore |
| **Dependency Injection** | Hilt |
| **Currency** | Indian Rupee (INR) |
| **Minimum Android Version** | Android 8.0 (API 26) |
| **Network Requirement** | Not required for core functionality |

---

## Features

<table>
<tr>
<td width="50%" valign="top">

### ◈ Accounts & Wallets

Manage multiple financial accounts and keep track of balances from one place.

</td>
<td width="50%" valign="top">

### ⇄ Transactions

Record income, expenses, transfers, refunds, and adjustments with accurate ledger tracking.

</td>
</tr>
<tr>
<td width="50%" valign="top">

### ◎ Financial Goals

Track savings, spending targets, and allocations with dedicated goal progress.

</td>
<td width="50%" valign="top">

### ◷ Subscriptions

Manage recurring payments with flexible billing schedules and payment tracking.

</td>
</tr>
<tr>
<td width="50%" valign="top">

### ↗ Loans

Keep track of borrowed and lent money, repayments, and interest separately.

</td>
<td width="50%" valign="top">

### ◫ Reports

Understand spending patterns, income, refunds, and financial activity.

</td>
</tr>
<tr>
<td width="50%" valign="top">

### ⇧ Data Import

Import transaction data through supported CSV formats.

</td>
<td width="50%" valign="top">

### ⛨ Encrypted Backups

Create encrypted backups to protect and preserve your financial records.

</td>
</tr>
</table>

---

## Screenshots

<div align="center">

<!-- Add actual application screenshots here -->

| Home | Goals |
|:---:|:---:|
| Coming soon | Coming soon |

| Transactions | Reports |
|:---:|:---:|
| Coming soon | Coming soon |

</div>

---

## Design

Monolith follows a dark, minimal visual language that prioritises readability and reduces unnecessary interface clutter.

| Token | Colour | Hex |
|---|---|---|
| Background | <code>#0D0E10</code> | `#0D0E10` |
| Surface | <code>#151619</code> | `#151619` |
| Elevated | <code>#1D1F23</code> | `#1D1F23` |
| Primary text | <code>#F4F4F5</code> | `#F4F4F5` |
| Secondary text | <code>#A1A1AA</code> | `#A1A1AA` |

**Typography:** Manrope

---

## Architecture

Monolith uses a layered architecture to keep presentation, business logic, and data management separate.

```text
com.monolith.finance/
│
├── core/
│   ├── backup/
│   ├── common/
│   ├── datetime/
│   ├── designsystem/
│   ├── money/
│   ├── navigation/
│   ├── storage/
│   └── util/
│
├── data/
│   ├── local/
│   └── repository/
│
├── domain/
│   ├── model/
│   └── usecase/
│
├── feature/
│   ├── home/
│   ├── goals/
│   ├── transactions/
│   ├── reports/
│   ├── subscriptions/
│   └── more/
│
└── di/