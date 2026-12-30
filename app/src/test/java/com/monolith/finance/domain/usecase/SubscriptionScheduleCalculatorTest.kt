package com.monolith.finance.domain.usecase

import com.monolith.finance.core.datetime.BillingInterval
import com.monolith.finance.core.datetime.IntervalUnit
import com.monolith.finance.core.money.Money
import com.monolith.finance.domain.model.BillingCycle
import org.junit.Assert.assertEquals
import org.junit.Test

class SubscriptionScheduleCalculatorTest {
    @Test
    fun standardCyclesMapToCanonicalIntervals() {
        assertEquals(BillingInterval(IntervalUnit.WEEK, 1), SubscriptionScheduleCalculator.canonicalInterval(BillingCycle.WEEKLY))
        assertEquals(BillingInterval(IntervalUnit.MONTH, 1), SubscriptionScheduleCalculator.canonicalInterval(BillingCycle.MONTHLY))
        assertEquals(BillingInterval(IntervalUnit.MONTH, 3), SubscriptionScheduleCalculator.canonicalInterval(BillingCycle.QUARTERLY))
        assertEquals(BillingInterval(IntervalUnit.MONTH, 6), SubscriptionScheduleCalculator.canonicalInterval(BillingCycle.HALF_YEARLY))
        assertEquals(BillingInterval(IntervalUnit.MONTH, 12), SubscriptionScheduleCalculator.canonicalInterval(BillingCycle.YEARLY))
        assertEquals(
            BillingInterval(IntervalUnit.DAY, 14),
            SubscriptionScheduleCalculator.canonicalInterval(BillingCycle.CUSTOM, IntervalUnit.DAY, 14),
        )
    }

    @Test
    fun monthlyAndAnnualEquivalentAreIntegerBased() {
        assertEquals(Money(74_900), SubscriptionScheduleCalculator.monthlyEquivalent(Money(74_900), BillingInterval(IntervalUnit.MONTH, 1)))
        assertEquals(Money(898_800), SubscriptionScheduleCalculator.annualEquivalent(Money(74_900), BillingInterval(IntervalUnit.MONTH, 1)))
        assertEquals(Money(25_000), SubscriptionScheduleCalculator.monthlyEquivalent(Money(75_000), BillingInterval(IntervalUnit.MONTH, 3)))
        assertEquals(Money(50_000), SubscriptionScheduleCalculator.monthlyEquivalent(Money(600_000), BillingInterval(IntervalUnit.YEAR, 1)))
        assertEquals(Money(10_000), SubscriptionScheduleCalculator.monthlyEquivalent(Money(1_440_000), BillingInterval(IntervalUnit.YEAR, 12)))
        assertEquals(Money(45_000), SubscriptionScheduleCalculator.monthlyEquivalent(Money(90_000), BillingInterval(IntervalUnit.MONTH, 2)))
        assertEquals(Money(433_333), SubscriptionScheduleCalculator.monthlyEquivalent(Money(100_000), BillingInterval(IntervalUnit.WEEK, 1)))
        assertEquals(Money(3_042), SubscriptionScheduleCalculator.monthlyEquivalent(Money(100), BillingInterval(IntervalUnit.DAY, 1)))
    }
}
