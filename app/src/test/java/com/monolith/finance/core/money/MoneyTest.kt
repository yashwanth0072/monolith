package com.monolith.finance.core.money

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigInteger

class MoneyTest {
    @Test
    fun additionAndSubtractionUsePaise() {
        assertEquals(Money(2_500), Money(1_000) + Money(1_500))
        assertEquals(Money(500), Money(2_000) - Money(1_500))
        assertEquals(Money(-1_000), -Money(1_000))
        assertEquals(Money(3_000), Money(1_000) * 3)
        assertTrue(Money(0).isZero)
        assertTrue(Money(100).isPositive)
        assertTrue(Money(-100).isNegative)
    }

    @Test
    fun comparisonWorks() {
        assertTrue(Money(100) < Money(200))
        assertTrue(Money(200) > Money(100))
        assertEquals(0, Money(500).compareTo(Money(500)))
    }

    @Test
    fun overflowIsProtected() {
        var threw = false
        try {
            Money(Long.MAX_VALUE) + Money(1)
        } catch (e: ArithmeticException) {
            threw = true
        }
        assertTrue(threw)
        threw = false
        try {
            Money(Long.MAX_VALUE) * 2
        } catch (e: ArithmeticException) {
            threw = true
        }
        assertTrue(threw)
    }

    @Test
    fun indianGroupingFormatsCorrectly() {
        assertEquals("₹1,23,456.78", MoneyFormatter.format(Money(12_345_678), trimZeroPaise = false))
        assertEquals("₹2,48,504", MoneyFormatter.format(Money(24_850_400)))
        assertEquals("₹340.50", MoneyFormatter.format(Money(34_050)))
        assertEquals("₹0", MoneyFormatter.format(Money.ZERO))
        assertEquals("-₹1,000", MoneyFormatter.format(Money(-100_000)))
        assertEquals("+₹42,000", MoneyFormatter.formatSigned(Money(4_200_000)))
        assertEquals("100", MoneyFormatter.format(Money(10_000), showSymbol = false))
    }

    @Test
    fun parsingIsExactAndRejectsInvalid() {
        assertEquals(Money(12_345_678), MoneyFormatter.parseInput("₹1,23,456.78"))
        assertEquals(Money(34_050), MoneyFormatter.parseInput("340.5"))
        assertEquals(Money(34_000), MoneyFormatter.parseInput("340.00"))
        assertEquals(Money(-50_000), MoneyFormatter.parseInput("-500"))
        assertEquals(Money(0), MoneyFormatter.parseInput("0"))
        assertNull(MoneyFormatter.parseInput("12.345"))
        assertNull(MoneyFormatter.parseInput("abc"))
        assertNull(MoneyFormatter.parseInput(""))
    }

    @Test
    fun largeValuesAreHandledWithoutFloatingPoint() {
        val huge = Money(Long.MAX_VALUE / 2)
        assertEquals(huge, MoneyFormatter.parseInput(MoneyFormatter.format(huge, showSymbol = false, trimZeroPaise = false)))
    }

    @Test
    fun interestUsesHalfUpRoundingWithIntegers() {
        assertEquals(Money(100), InterestMath.interestForPeriod(Money(10_000), 100)) // 1% of 100 = 1.00
        assertEquals(Money(1), InterestMath.interestForPeriod(Money(1), 5000)) // 0.5 paise -> 1
        assertEquals(Money(0), InterestMath.interestForPeriod(Money(1), 4999)) // 0.4999 -> 0
        val principal = Money(BigInteger("9000000000000000000").longValueExact())
        assertEquals(Money(90_000_000_000_000_000L), InterestMath.interestForPeriod(principal, 100))
    }
}
