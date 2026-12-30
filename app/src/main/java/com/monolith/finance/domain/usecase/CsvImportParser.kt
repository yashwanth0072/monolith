package com.monolith.finance.domain.usecase

import com.monolith.finance.core.money.Money
import com.monolith.finance.core.money.MoneyFormatter
import com.monolith.finance.domain.model.EntryKind
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

data class ParsedCsvRow(
    val lineNumber: Int,
    val dateEpochDay: Long?,
    val description: String,
    val amount: Money,
    val kind: EntryKind,
    val categoryName: String?,
    val error: String?,
)

object CsvImportParser {
    private val dateFormatters = listOf(
        DateTimeFormatter.ISO_LOCAL_DATE,
        DateTimeFormatter.ofPattern("dd/MM/yyyy"),
        DateTimeFormatter.ofPattern("dd-MM-yyyy"),
        DateTimeFormatter.ofPattern("yyyy/MM/dd"),
        DateTimeFormatter.ofPattern("d/M/yyyy"),
    )

    fun parse(content: String): List<ParsedCsvRow> {
        val records = parseCsvRecords(content)
        if (records.isEmpty()) return emptyList()
        val header = records.first().map { normalize(it) }
        val dateIdx = findColumn(header, "date", "transactiondate", "txndate", "valuedate", "posteddate")
        val descIdx = findColumn(header, "description", "merchant", "details", "narration", "payee", "title", "name")
        val amountIdx = findColumn(header, "amount", "value", "transactionamount")
        val typeIdx = findColumn(header, "type", "transactiontype", "drcr", "direction")
        val categoryIdx = findColumn(header, "category")
        val debitIdx = findColumn(header, "debit", "withdrawal", "debitamount")
        val creditIdx = findColumn(header, "credit", "deposit", "creditamount")

        if (dateIdx == null || descIdx == null || (amountIdx == null && debitIdx == null && creditIdx == null)) {
            return listOf(
                ParsedCsvRow(
                    lineNumber = 2,
                    dateEpochDay = null,
                    description = "",
                    amount = Money.ZERO,
                    kind = EntryKind.EXPENSE,
                    categoryName = null,
                    error = "CSV must include date, description and amount (or debit/credit) columns",
                ),
            )
        }

        val rows = mutableListOf<ParsedCsvRow>()
        records.drop(1).forEachIndexed { index, columns ->
            val lineNumber = index + 2
            if (columns.all { it.isBlank() }) return@forEachIndexed
            val rawDate = columns.getOrNull(dateIdx)?.trim().orEmpty()
            val description = columns.getOrNull(descIdx)?.trim().orEmpty()
            val rawCategory = categoryIdx?.let { columns.getOrNull(it)?.trim() }?.takeIf { it.isNotEmpty() }
            val date = parseDate(rawDate)
            val typeText = typeIdx?.let { columns.getOrNull(it)?.trim() }.orEmpty().lowercase()

            var error: String? = null
            var amount: Money? = null
            var kind = EntryKind.EXPENSE

            val debitText = debitIdx?.let { columns.getOrNull(it)?.trim() }.orEmpty()
            val creditText = creditIdx?.let { columns.getOrNull(it)?.trim() }.orEmpty()

            if (amountIdx != null) {
                val rawAmount = columns.getOrNull(amountIdx)?.trim().orEmpty()
                val parsed = parseAmount(rawAmount)
                if (parsed == null) {
                    error = "Invalid amount: $rawAmount"
                    amount = Money.ZERO
                } else {
                    amount = parsed
                    val normalizedType = normalizeType(typeText)
                    kind = when {
                        normalizedType == EntryKind.EXPENSE -> EntryKind.EXPENSE
                        normalizedType == EntryKind.INCOME -> EntryKind.INCOME
                        parsed.isNegative -> EntryKind.EXPENSE
                        else -> EntryKind.INCOME
                    }
                    amount = Money(if (parsed.isNegative) -parsed.paise else parsed.paise)
                }
            } else {
                val hasDebit = debitText.isNotBlank() && debitText != "0"
                val hasCredit = creditText.isNotBlank() && creditText != "0"
                when {
                    hasDebit && !hasCredit -> {
                        amount = parseAmount(debitText)?.let { Money(if (it.isNegative) -it.paise else it.paise) }
                        kind = EntryKind.EXPENSE
                        if (amount == null) error = "Invalid debit amount: $debitText"
                    }
                    hasCredit && !hasDebit -> {
                        amount = parseAmount(creditText)?.let { Money(if (it.isNegative) -it.paise else it.paise) }
                        kind = EntryKind.INCOME
                        if (amount == null) error = "Invalid credit amount: $creditText"
                    }
                    else -> {
                        amount = Money.ZERO
                        error = "Missing amount"
                    }
                }
            }

            if (date == null && error == null) error = "Invalid date: $rawDate"
            if (description.isBlank() && error == null) error = "Missing description"
            if (amount != null && amount!!.paise <= 0L && error == null) error = "Amount must be greater than zero"

            rows.add(
                ParsedCsvRow(
                    lineNumber = lineNumber,
                    dateEpochDay = date,
                    description = description,
                    amount = amount ?: Money.ZERO,
                    kind = kind,
                    categoryName = rawCategory,
                    error = error,
                ),
            )
        }
        return rows
    }

    fun fingerprint(accountId: Long, dateEpochDay: Long, kind: EntryKind, amount: Money, description: String): String {
        val raw = "$accountId|$dateEpochDay|${kind.name}|${amount.paise}|${description.trim().lowercase()}"
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(StandardCharsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun parseAmount(raw: String): Money? {
        if (raw.isBlank()) return null
        val cleaned = raw.replace("(", "").replace(")", "").replace("\u20B9", "").trim()
        val parsed = MoneyFormatter.parseInput(cleaned) ?: return null
        return parsed
    }

    private fun parseDate(raw: String): Long? {
        if (raw.isBlank()) return null
        dateFormatters.forEach { formatter ->
            try {
                return LocalDate.parse(raw, formatter).toEpochDay()
            } catch (_: DateTimeParseException) {
            }
        }
        return null
    }

    private fun normalizeType(text: String): EntryKind? = when (text.trim().lowercase()) {
        "expense", "debit", "withdrawal", "dr", "out", "outflow" -> EntryKind.EXPENSE
        "income", "credit", "deposit", "cr", "in", "inflow" -> EntryKind.INCOME
        else -> null
    }

    private fun normalize(value: String): String =
        value.trim().lowercase().replace(" ", "").replace("_", "").replace("-", "")

    private fun findColumn(header: List<String>, vararg aliases: String): Int? {
        val normalizedAliases = aliases.map { normalize(it) }.toSet()
        return header.indexOfFirst { it in normalizedAliases }.takeIf { it >= 0 }
    }

    private fun parseCsvRecords(content: String): List<List<String>> {
        val records = mutableListOf<List<String>>()
        var field = StringBuilder()
        var record = mutableListOf<String>()
        var inQuotes = false
        var i = 0
        val text = content.removePrefix("\uFEFF")
        while (i < text.length) {
            val c = text[i]
            if (inQuotes) {
                when {
                    c == '"' && i + 1 < text.length && text[i + 1] == '"' -> {
                        field.append('"')
                        i++
                    }
                    c == '"' -> inQuotes = false
                    else -> field.append(c)
                }
            } else {
                when (c) {
                    '"' -> inQuotes = true
                    ',' -> {
                        record.add(field.toString())
                        field = StringBuilder()
                    }
                    '\r' -> {
                        if (i + 1 < text.length && text[i + 1] == '\n') i++
                        record.add(field.toString())
                        if (record.any { it.isNotBlank() } || records.isEmpty()) records.add(record)
                        record = mutableListOf()
                        field = StringBuilder()
                    }
                    '\n' -> {
                        record.add(field.toString())
                        if (record.any { it.isNotBlank() } || records.isEmpty()) records.add(record)
                        record = mutableListOf()
                        field = StringBuilder()
                    }
                    else -> field.append(c)
                }
            }
            i++
        }
        if (field.isNotEmpty() || record.isNotEmpty()) {
            record.add(field.toString())
            records.add(record)
        }
        return records
    }
}
