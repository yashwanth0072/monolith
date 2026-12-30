package com.monolith.finance.domain.usecase

import com.monolith.finance.core.datetime.BillingInterval
import com.monolith.finance.core.datetime.IntervalUnit
import com.monolith.finance.core.datetime.RecurrenceCalculator
import com.monolith.finance.core.money.InterestMath
import com.monolith.finance.core.money.Money
import com.monolith.finance.domain.model.BillingCycle
import com.monolith.finance.domain.model.DomainException
import com.monolith.finance.domain.model.Subscription
import java.time.LocalDate

object SubscriptionScheduleCalculator {
    fun canonicalInterval(cycle: BillingCycle, customUnit: IntervalUnit? = null, customCount: Int? = null): BillingInterval =
        when (cycle) {
            BillingCycle.WEEKLY -> BillingInterval(IntervalUnit.WEEK, 1)
            BillingCycle.MONTHLY -> BillingInterval(IntervalUnit.MONTH, 1)
            BillingCycle.QUARTERLY -> BillingInterval(IntervalUnit.MONTH, 3)
            BillingCycle.HALF_YEARLY -> BillingInterval(IntervalUnit.MONTH, 6)
            BillingCycle.YEARLY -> BillingInterval(IntervalUnit.MONTH, 12)
            BillingCycle.CUSTOM -> {
                val unit = customUnit ?: throw DomainException("Custom billing requires an interval unit")
                val count = customCount ?: throw DomainException("Custom billing requires an interval count")
                if (count < 1) throw DomainException("Custom billing interval must be at least 1")
                BillingInterval(unit, count)
            }
        }

    fun intervalOf(subscription: Subscription): BillingInterval =
        BillingInterval(subscription.intervalUnit, subscription.intervalCount).also {
            if (it.count < 1) throw DomainException("Billing interval count must be at least 1")
        }

    fun occurrenceDates(subscription: Subscription, fromInclusive: LocalDate, toInclusive: LocalDate): List<LocalDate> =
        RecurrenceCalculator.occurrencesBetween(
            anchor = LocalDate.ofEpochDay(subscription.startDateEpochDay),
            interval = intervalOf(subscription),
            fromInclusive = fromInclusive,
            toInclusive = toInclusive,
        )

    fun nextDueDate(subscription: Subscription, today: LocalDate): LocalDate {
        val anchor = LocalDate.ofEpochDay(subscription.startDateEpochDay)
        val interval = intervalOf(subscription)
        return RecurrenceCalculator.nextOccurrenceOnOrAfter(anchor, interval, maxOf(today, anchor))
    }

    fun monthlyEquivalent(amount: Money, interval: BillingInterval): Money {
        require(interval.count >= 1)
        return when (interval.unit) {
            IntervalUnit.DAY -> InterestMath.proRata(amount, 365L, 12L * interval.count)
            IntervalUnit.WEEK -> InterestMath.proRata(amount, 52L, 12L * interval.count)
            IntervalUnit.MONTH -> InterestMath.proRata(amount, 1L, interval.count.toLong())
            IntervalUnit.YEAR -> InterestMath.proRata(amount, 1L, 12L * interval.count)
        }
    }

    fun annualEquivalent(amount: Money, interval: BillingInterval): Money =
        monthlyEquivalent(amount, interval) * 12
}
