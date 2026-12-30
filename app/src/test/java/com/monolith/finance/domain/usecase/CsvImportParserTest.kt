package com.monolith.finance.domain.usecase

import com.monolith.finance.core.money.Money
import com.monolith.finance.domain.model.EntryKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class CsvImportParserTest {
    @Test
    fun parsesSignedAmountsAndTypes() {
        val csv = """
            Date,Description,Amount,Category
            2026-12-01,Blue Bottle Coffee,-340.50,Dining
            2026-12-02,Studio Retainer,42000,Freelance
        """.trimIndent()
        val rows = CsvImportParser.parse(csv)
        assertEquals(2, rows.size)
        assertEquals(EntryKind.EXPENSE, rows[0].kind)
        assertEquals(Money(34_050), rows[0].amount)
        assertEquals("Dining", rows[0].categoryName)
        assertNull(rows[0].error)
        assertEquals(EntryKind.INCOME, rows[1].kind)
        assertEquals(Money(4_200_000), rows[1].amount)
    }

    @Test
    fun supportsDebitCreditAndQuotedFields() {
        val csv = """
            Date,Description,Debit,Credit
            01/12/2026,"Groceries, weekly",1200,
            02/12/2026,Salary,,50000.00
        """.trimIndent()
        val rows = CsvImportParser.parse(csv)
        assertEquals(2, rows.size)
        assertEquals(EntryKind.EXPENSE, rows[0].kind)
        assertEquals("Groceries, weekly", rows[0].description)
        assertEquals(Money(120_000), rows[0].amount)
        assertEquals(EntryKind.INCOME, rows[1].kind)
        assertEquals(Money(5_000_000), rows[1].amount)
    }

    @Test
    fun reportsInvalidRows() {
        val csv = "Date,Description,Amount\nnot-a-date,Coffee,-100\n2026-12-01,,20\n2026-12-01,Lunch,abc"
        val rows = CsvImportParser.parse(csv)
        assertEquals(3, rows.size)
        rows.forEach { assertNotNull(it.error) }
    }

    @Test
    fun handlesTypeColumnOverridingPositiveAmount() {
        val csv = "Date,Description,Amount,Type\n2026-12-03,Metro,75,Expense\n2026-12-04,Cashback,50,Income"
        val rows = CsvImportParser.parse(csv)
        assertEquals(EntryKind.EXPENSE, rows[0].kind)
        assertEquals(Money(7_500), rows[0].amount)
        assertEquals(EntryKind.INCOME, rows[1].kind)
        assertEquals(Money(5_000), rows[1].amount)
    }
}
